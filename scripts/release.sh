#!/usr/bin/env bash
# Publishes a version of the app. Run by the release jobs of GitLab: release.sh patch|minor|major
set -euo pipefail

BUILD_FILE=app/build.gradle.kts
API="$CI_API_V4_URL/projects/$CI_PROJECT_ID"
REMOTE="https://gitlab-ci-token:$CI_JOB_TOKEN@$CI_SERVER_HOST/$CI_PROJECT_PATH.git"

fail() {
    echo "$1" >&2
    exit 1
}

call_api() {
    curl -sS -H "JOB-TOKEN: $CI_JOB_TOKEN" "$@"
}

# The value of versionCode or versionName.
read_version() {
    sed -nE "s/^ *$1 = \"?([0-9.]+)\"?\$/\1/p" "$BUILD_FILE"
}

next_version() {
    local major minor patch
    IFS=. read -r major minor patch <<< "$1"
    case "$2" in
        patch) echo "$major.$minor.$((patch + 1))" ;;
        minor) echo "$major.$((minor + 1)).0" ;;
        major) echo "$((major + 1)).0.0" ;;
        *) fail "Unknown kind of release: $2" ;;
    esac
}

# Everything that can be refused is checked before the build, which takes minutes.
[[ -n "${RELEASE_KEYSTORE:-}" && -n "${RELEASE_KEYSTORE_PASSWORD:-}" ]] ||
    fail "Set RELEASE_KEYSTORE and RELEASE_KEYSTORE_PASSWORD in the CI/CD variables. See README.md."
RELEASE_KEYSTORE_FILE=$(mktemp)
export RELEASE_KEYSTORE_FILE
trap 'rm -f "$RELEASE_KEYSTORE_FILE"' EXIT
base64 -d <<< "$RELEASE_KEYSTORE" > "$RELEASE_KEYSTORE_FILE" 2> /dev/null ||
    fail "RELEASE_KEYSTORE is not valid base64. Was something else copied with it, like a final %?"
keytool -list -keystore "$RELEASE_KEYSTORE_FILE" -storepass:env RELEASE_KEYSTORE_PASSWORD -alias m3-clock > /dev/null ||
    fail "The key cannot be opened. Check RELEASE_KEYSTORE_PASSWORD, and that the key is named m3-clock."
git config --global --add safe.directory "$CI_PROJECT_DIR"
tip=$(git ls-remote "$REMOTE" "refs/heads/$CI_COMMIT_BRANCH" | cut -f1)
[[ "$tip" == "$CI_COMMIT_SHA" ]] ||
    fail "$CI_COMMIT_BRANCH has changed since this pipeline. Start the release from a new one: Build > Pipelines > New pipeline."
git push --quiet --dry-run "$REMOTE" "HEAD:refs/heads/$CI_COMMIT_BRANCH" ||
    fail "This job may not push. See the settings to change in README.md."

version=$(read_version versionName)
code=$(read_version versionCode)
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ && "$code" =~ ^[0-9]+$ ]] || fail "Cannot read the version in $BUILD_FILE."

status=$(call_api -o /dev/null -w '%{http_code}' "$API/releases/v$version")
case "$status" in
    200)
        version=$(next_version "$version" "$1")
        code=$((code + 1))
        sed -i -E "s/^( *versionCode = ).*/\1$code/; s/^( *versionName = ).*/\1\"$version\"/" "$BUILD_FILE"
        ;;
    404) echo "Version $version was never released: it keeps its number." ;;
    *) fail "GitLab answered $status when asked about version $version." ;;
esac
scripts/release-changelog.sh "$version"
git add "$BUILD_FILE" CHANGELOG.md app/src/main/res/raw*/changelog.md
if ! git diff --cached --quiet; then
    # The address GitLab gives to those who hide theirs.
    git -c user.name="$GITLAB_USER_NAME" \
        -c user.email="$GITLAB_USER_ID-$GITLAB_USER_LOGIN@users.noreply.$CI_SERVER_HOST" \
        commit --quiet --message "chore(release): $version [skip ci]"
fi
commit=$(git rev-parse HEAD)
echo "Releasing $version ($code) from $commit"

# After the commit, because the APK contains the commit it was built from.
./gradlew lintRelease assembleRelease bundleRelease

apk="m3-clock-$version.apk"
apk_url="$API/packages/generic/m3-clock/$version/$apk"
mkdir -p release
cp app/build/outputs/apk/release/app-release.apk "release/$apk"
cp app/build/outputs/bundle/release/app-release.aab "release/m3-clock-$version.aab"
cp app/build/outputs/mapping/release/mapping.txt release/

# Nothing is published before this line. It fails if the branch changed during the build.
git push --quiet "$REMOTE" "HEAD:refs/heads/$CI_COMMIT_BRANCH"
call_api --fail-with-body --upload-file "release/$apk" "$apk_url"
# Also creates the tag.
call_api --fail-with-body -H "Content-Type: application/json" "$API/releases" --data @- << EOF
{
  "name": "M3 Clock $version",
  "tag_name": "v$version",
  "ref": "$commit",
  "description": "M3 Clock $version, for Android 8.0 or later.",
  "assets": {
    "links": [{
      "name": "$apk",
      "url": "$apk_url",
      "direct_asset_path": "/m3-clock.apk",
      "link_type": "package"
    }]
  }
}
EOF
echo "Released $version"

# The app is released by now: a problem with GitHub must not look like a failed release, which would be started again.
if [[ -n "${GITHUB_TOKEN:-}" ]]; then
    scripts/github-release.sh ||
        echo "WARNING: the release is on GitLab, but not on GitHub. Start the job github-release to copy it." >&2
fi
