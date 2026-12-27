#!/usr/bin/env bash
set -euo pipefail

repo=${GH_REPO:?Set GH_REPO to owner/repository}
tag=latest-apk
title='最新版のAPKとAAB'
release_api="repos/$repo/releases"
release_url="https://github.com/$repo/releases"
download_url="$release_url/download/$tag"

fail() {
  echo "::error::$*" >&2
  exit 1
}

releases=$(gh api --paginate "$release_api?per_page=100" | jq -s 'add')
current=$(jq -ce --arg tag "$tag" '
  map(select(.tag_name == $tag))
  | if length > 1 then error("Multiple releases found for " + $tag) else first // {} end
' <<< "$releases")

notes='| アプリ | 版 | 通常APK | preview APK | AAB |
| --- | --- | --- | --- | --- |'
asset_names=()
source_tags=()
source_names=()

# Validate every source asset before making any changes to the release.
while IFS='|' read -r module app_name normal_suffix; do
  source_release=$(jq -ce --arg prefix "$module-v" '
    map(select(.draft == false and .prerelease == false)
      | select(.tag_name | startswith($prefix))
      | (.tag_name | ltrimstr($prefix)) as $version
      | select($version | test("^[0-9]+\\.[0-9]+\\.[0-9]+$"))
      | . + {version: $version})
    | max_by(.version | split(".") | map(tonumber)) // empty
  ' <<< "$releases") || fail "No published release found for $module"
  source_tag=$(jq -r '.tag_name' <<< "$source_release")
  version=$(jq -r '.version' <<< "$source_release")

  while IFS='|' read -r source_name asset_name; do
    source_asset=$(jq -ce --arg name "$source_name" '
      .assets[] | select(.name == $name and .state == "uploaded" and .size > 0)
    ' <<< "$source_release") || fail "Missing, incomplete or empty asset in $source_tag: $source_name"

    index=${#asset_names[@]}
    asset_names+=("$asset_name")
    digest=$(jq -r '.digest // empty' <<< "$source_asset")
    if [[ -n "$digest" ]] && jq -e --arg name "$asset_name" --arg digest "$digest" '
      any(.assets[]?; .name == $name and .state == "uploaded" and .size > 0 and .digest == $digest)
    ' <<< "$current" > /dev/null; then
      continue
    fi
    source_tags[index]=$source_tag
    source_names[index]=$source_name
  done <<ASSETS
$module-$version$normal_suffix.apk|$module.apk
$module-$version-preview.apk|$module-preview.apk
$module-$version$normal_suffix.aab|$module.aab
ASSETS

  notes+=$'\n'"| $app_name | [$version]($release_url/tag/$source_tag) | [APK]($download_url/$module.apk) | [APK]($download_url/$module-preview.apk) | [AAB]($download_url/$module.aab) |"
done <<'APPS'
pollution-study|公害防止管理者 水質 問題演習|-play
energy-manager|エネルギー管理士 問題演習|-play
color-sort-factory|Color Sort Factory|
roll-escape|Roll & Escape|
water-calculator|水質・排水計算|
booklet-maker|折り本・コピー本メーカー|
denken3-calculation|電験三種 計算ドリル|
APPS

extra_asset_ids=$(jq -r '
  .assets[]? | .name as $name | select($ARGS.positional | index($name) | not) | .id
' --args "${asset_names[@]}" <<< "$current")

if (( ${#source_names[@]} == 0 )) && [[ -z "$extra_asset_ids" ]] &&
  jq -e --arg title "$title" --arg notes "$notes" '
    .draft == false and .prerelease == false and .name == $title and .body == $notes
  ' <<< "$current" > /dev/null; then
  if latest=$(gh api "$release_api/latest" --jq '.tag_name' 2>&1); then
    if [[ "$latest" == "$tag" ]]; then
      echo "Release $tag already has the expected APKs and AABs and is Latest"
      exit 0
    fi
  elif [[ "$latest" != *'HTTP 404'* ]]; then
    fail "Could not look up the Latest release: $latest"
  fi
fi

# Stage all changed assets before replacing any published download.
temp_dir=$(mktemp -d)
trap 'rm -rf "$temp_dir"' EXIT
upload_paths=()
for i in "${!source_names[@]}"; do
  source_name=${source_names[i]}
  path="$temp_dir/${asset_names[i]}"
  gh release download "${source_tags[i]}" --pattern "$source_name" --output "$path"
  [[ -s "$path" ]] || fail "Downloaded an empty asset: $source_name"
  upload_paths+=("$path")
done

if [[ "$current" == '{}' ]]; then
  gh release create "$tag" --title "$title" --notes '' --draft --latest=false
fi
if (( ${#source_names[@]} > 0 )); then
  gh release upload "$tag" "${upload_paths[@]}" --clobber
fi
if [[ -n "$extra_asset_ids" ]]; then
  while IFS= read -r id; do
    gh api --method DELETE "$release_api/assets/$id"
  done <<< "$extra_asset_ids"
fi
gh release edit "$tag" --title "$title" --notes "$notes" --draft=false --prerelease=false --latest
