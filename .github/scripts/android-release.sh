#!/usr/bin/env bash
# Source from a Bash step running with errexit and pipefail.

install_bundletool() {
  curl --fail --silent --show-error --location \
    https://github.com/google/bundletool/releases/download/1.18.3/bundletool-all-1.18.3.jar \
    --output "$RUNNER_TEMP/bundletool.jar"

  local digest
  digest=$(openssl dgst -sha256 -r "$RUNNER_TEMP/bundletool.jar" | cut -d ' ' -f 1)
  if [[ "$digest" != a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29 ]]; then
    echo "::error::Unexpected bundletool download checksum"
    return 1
  fi
}

setup_android_release_signing() {
  local missing=0 secret upload_subject
  for secret in ANDROID_KEYSTORE_BASE64 ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_ALIAS; do
    if [[ -z "${!secret-}" ]]; then
      echo "::error::Missing required secret $secret"
      missing=1
    fi
  done
  if (( missing )); then
    return 1
  fi

  umask 077
  signing_dir=$(mktemp -d "$RUNNER_TEMP/android-release-signing.XXXXXX")
  trap 'rm -rf -- "$signing_dir"' EXIT
  trap 'exit 130' INT
  trap 'exit 143' TERM
  export ANDROID_KEYSTORE_PATH="$signing_dir/upload.keystore"
  printf '%s' "$ANDROID_KEYSTORE_BASE64" | base64 --decode > "$ANDROID_KEYSTORE_PATH"
  unset ANDROID_KEYSTORE_BASE64

  # Read the alias and password from the environment without passing them on the command line.
  # JDK 17's default keystore provider supports PKCS12 and JKS.
  cat > "$signing_dir/ExportCertificate.java" <<'JAVA'
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;

class ExportCertificate {
    public static void main(String[] args) throws Exception {
        var keystore = KeyStore.getInstance(
                new File(System.getenv("ANDROID_KEYSTORE_PATH")),
                System.getenv("ANDROID_KEYSTORE_PASSWORD").toCharArray());
        var certificate = keystore.getCertificate(System.getenv("ANDROID_KEY_ALIAS"));
        if (certificate == null) {
            throw new IllegalArgumentException("Upload certificate not found");
        }
        Files.write(Path.of(args[0]), certificate.getEncoded());
    }
}
JAVA
  if ! java "$signing_dir/ExportCertificate.java" "$signing_dir/upload.der" > /dev/null 2>&1; then
    echo "::error::Cannot export the upload certificate. Check ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD and ANDROID_KEY_ALIAS."
    return 1
  fi
  upload_subject=$(openssl x509 -inform DER -in "$signing_dir/upload.der" -noout -subject -nameopt RFC2253)
  if [[ "$upload_subject" =~ (^subject=[[:space:]]*|,)CN=Android\ Debug(,|$) ]]; then
    echo "::error::The upload certificate is an Android debug certificate"
    return 1
  fi
  upload_digest=$(openssl dgst -sha256 -r "$signing_dir/upload.der" | cut -d ' ' -f 1)

  keytool -importcert -noprompt -alias expected-signer -file "$signing_dir/upload.der" \
    -keystore "$signing_dir/verification.p12" -storepass verification-only
}

check_application_id() {
  local artifact=$1 expected_id=$2 actual_id=$3
  if [[ "$actual_id" != "$expected_id" ]]; then
    echo "::error::${artifact##*/} has application ID $actual_id, expected $expected_id"
    return 1
  fi
}

verify_release_apk() {
  local apk=$1 expected_id=$2 apk_digest application_id
  local build_tools="$ANDROID_HOME/build-tools/36.0.0"
  apk_digest=$("$build_tools/apksigner" verify --print-certs "$apk" |
    awk '/^Signer #[0-9]+ certificate SHA-256 digest:/ {print $NF}')
  if [[ "$apk_digest" != "$upload_digest" ]]; then
    echo "::error::${apk##*/} must be signed by the upload certificate"
    return 1
  fi
  application_id=$("$build_tools/aapt2" dump packagename "$apk")
  check_application_id "$apk" "$expected_id" "$application_id"
}

verify_release_aab() {
  local aab=$1 expected_id=$2 application_id
  jarsigner -verify -strict -keystore "$signing_dir/verification.p12" \
    -storepass verification-only "$aab" expected-signer
  application_id=$(java -jar "$RUNNER_TEMP/bundletool.jar" dump manifest --bundle="$aab" --xpath=/manifest/@package)
  check_application_id "$aab" "$expected_id" "$application_id"
}
