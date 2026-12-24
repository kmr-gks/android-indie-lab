#!/usr/bin/env bash
set -euo pipefail

latest=false
if [[ ${1-} == --latest ]]; then
  latest=true
  shift
fi

if (( $# < 4 )); then
  echo 'Usage: publish-release.sh [--latest] APP_NAME VERSION TAG ASSET [ASSET ...]' >&2
  exit 2
fi

app_name=$1 version=$2 tag=$3
shift 3
files=("$@")
title="$app_name $version"
commit=$(git rev-parse HEAD)
repo=${GH_REPO:?Set GH_REPO to owner/repository}
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ || "$tag" != ?*-v"$version" ]]; then
  echo "::error::Expected a tag in the form APP-vVERSION"
  exit 2
fi

prefix=${tag%"$version"}
assets=()
for file in "${files[@]}"; do
  if [[ ! -f "$file" || ! -s "$file" ]]; then
    echo "::error::Missing or empty release asset: ${file##*/}"
    exit 1
  fi
  assets+=("${file##*/}")
done

# A successful lookup can return no exact match. API failures stop publication.
refs=$(gh api --paginate "repos/$repo/git/matching-refs/tags/$prefix")
tag_object=$(jq -s --arg ref "refs/tags/$tag" '.[][] | select(.ref == $ref) | .object' <<< "$refs")
tag_commit=
if [[ -n "$tag_object" ]]; then
  while [[ $(jq -r '.type' <<< "$tag_object") == tag ]]; do
    tag_sha=$(jq -er '.sha' <<< "$tag_object")
    tag_object=$(gh api "repos/$repo/git/tags/$tag_sha" --jq '.object')
  done
  tag_commit=$(jq -er 'select(.type == "commit") | .sha' <<< "$tag_object")
fi
if [[ -n "$tag_commit" && "$tag_commit" != "$commit" ]]; then
  echo "::error::Tag $tag already points to a different commit"
  exit 1
fi

releases=$(gh api --paginate "repos/$repo/releases?per_page=100" |
  jq -s --arg tag "$tag" '[.[][] | select(.tag_name == $tag)]')
release_count=$(jq 'length' <<< "$releases")
case "$release_count" in
  0) ;;
  1)
    if [[ $(jq -r '.[0].draft' <<< "$releases") == false ]]; then
      if [[ "$tag_commit" == "$commit" ]] && jq -e --arg title "$title" '
        .[0] | .name == $title and
        ((.assets | map(select(.state == "uploaded" and .size > 0) | .name) | sort) == ($ARGS.positional | sort)) and
        ((.assets | length) == ($ARGS.positional | length))
        ' --args "${assets[@]}" <<< "$releases" > /dev/null; then
        echo "Release $tag is already published with the expected title and assets"
        exit 0
      fi
      echo "::error::Published release $tag does not match the expected tag, title and assets"
      exit 1
    fi
    ;;
  *) echo "::error::Multiple releases found for $tag"; exit 1 ;;
esac

previous_tag=$(jq -rs --arg prefix "refs/tags/$prefix" --arg version "$version" '
  def version_parts: split(".") | map(tonumber);
  ($version | version_parts) as $current
  | [.[][] | .ref | select(startswith($prefix)) | ltrimstr($prefix)
     | select(test("^[0-9]+\\.[0-9]+\\.[0-9]+$"))
     | {version: ., parts: version_parts} | select(.parts < $current)]
  | sort_by(.parts) | last | .version // empty
' <<< "$refs")
if [[ -n "$previous_tag" ]]; then
  notes=$(gh api --method POST "repos/$repo/releases/generate-notes" \
    -f tag_name="$tag" -f target_commitish="$commit" -f previous_tag_name="$prefix$previous_tag" --jq '.body')
else
  # Without a previous app tag, GitHub would choose a comparison across the repository.
  notes="初回リリース — $title"
fi

if [[ "$release_count" == 0 ]]; then
  gh release create "$tag" --target "$commit" --title "$title" --notes "$notes" --draft --latest=false
fi
gh release upload "$tag" "${files[@]}" --clobber
gh release edit "$tag" --target "$commit" --title "$title" --notes "$notes" --draft=false --latest="$latest"
