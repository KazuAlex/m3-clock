#!/usr/bin/env bash
# Copies the latest release of GitLab to GitHub. Can be run again: it only does what is missing.
set -euo pipefail

GITLAB="$CI_API_V4_URL/projects/$CI_PROJECT_ID"
GITHUB="https://api.github.com/repos/$GITHUB_REPOSITORY"
UPLOADS="https://uploads.github.com/repos/$GITHUB_REPOSITORY"

[[ -n "${GITHUB_TOKEN:-}" ]] || {
    echo "Set GITHUB_TOKEN in the CI/CD variables. See README.md." >&2
    exit 1
}

call_github() {
    curl -sS --fail-with-body -H "Authorization: Bearer $GITHUB_TOKEN" -H "X-GitHub-Api-Version: 2022-11-28" "$@"
}

latest=$(curl -sS --fail-with-body -H "JOB-TOKEN: $CI_JOB_TOKEN" "$GITLAB/releases?per_page=1" | jq '.[0] // empty')
[[ -n "$latest" ]] || {
    echo "There is no release on GitLab yet." >&2
    exit 1
}
tag=$(jq -r .tag_name <<< "$latest")
commit=$(jq -r .commit.id <<< "$latest")
version=${tag#v}
apk="m3-clock-$version.apk"

file=$(mktemp)
trap 'rm -f "$file"' EXIT
curl -sSL --fail -H "JOB-TOKEN: $CI_JOB_TOKEN" -o "$file" "$GITLAB/packages/generic/m3-clock/$version/$apk"

# The mirror also copies the tag, but only a few minutes later.
git config --global --add safe.directory "$CI_PROJECT_DIR"
git push --quiet "https://x-access-token:$GITHUB_TOKEN@github.com/$GITHUB_REPOSITORY.git" "$commit:refs/tags/$tag"

release=$(call_github "$GITHUB/releases?per_page=100" | jq --arg tag "$tag" 'map(select(.tag_name == $tag))[0] // empty')
if [[ -z "$release" ]]; then
    body=$(jq '{tag_name, name, body: .description}' <<< "$latest")
    release=$(call_github "$GITHUB/releases" --data "$body")
fi

id=$(jq .id <<< "$release")
asset=$(jq --arg apk "$apk" '.assets // [] | map(select(.name == $apk))[0] // empty' <<< "$release")
if [[ -n "$asset" && $(jq -r .state <<< "$asset") != uploaded ]]; then
    # What an interrupted upload leaves behind.
    call_github -X DELETE "$GITHUB/releases/assets/$(jq .id <<< "$asset")"
    asset=
fi
if [[ -z "$asset" ]]; then
    call_github -o /dev/null -H "Content-Type: application/vnd.android.package-archive" \
        --data-binary "@$file" "$UPLOADS/releases/$id/assets?name=$apk"
fi
echo "$tag is on GitHub: https://github.com/$GITHUB_REPOSITORY/releases/tag/$tag"
