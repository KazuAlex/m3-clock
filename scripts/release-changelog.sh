#!/usr/bin/env bash
# Moves the unreleased changes under a version, in the changelog and its translations: release-changelog.sh 1.2.3
# Without unreleased changes, or when the version is already there, nothing changes.
set -euo pipefail

version=$1
cd "$(dirname "$0")/.."

for file in CHANGELOG.md app/src/main/res/raw*/changelog.md; do
    if grep -q "^## ${version//./\\.} - " "$file" ||
        ! sed -n '/^## Unreleased$/,/^## [0-9]/p' "$file" | grep '^- ' > /dev/null; then
        continue
    fi
    sed -i "s/^## Unreleased$/## Unreleased\n\n## $version - $(date -u +%F)/" "$file"
done
