#!/bin/sh
# Copies tabletop-kit's skin fixtures at a release into the skins module's tests, with the version they came from.
# The reader and the arithmetic in skins/ are checked against them: update them when the kit moves to a newer format.
#
# Usage: scripts/update-skin-fixtures.sh <kit version, such as 1.33.0> [path to a tabletop-kit checkout]
set -eu

version="${1:?Usage: scripts/update-skin-fixtures.sh <kit version> [tabletop-kit checkout]}"
kit="${2:-../tabletop-kit}"
target="$(dirname "$0")/../skins/src/test/resources/tabletop-kit"

git -C "$kit" rev-parse --verify --quiet "v$version^{commit}" > /dev/null || {
    echo "update-skin-fixtures: no tag v$version in $kit (try: git -C $kit fetch --tags)" >&2
    exit 1
}
for name in skin-format.json skin-vectors.json; do
    git -C "$kit" show "v$version:Tests/PaintedSkinsTests/Fixtures/$name" > "$target/$name"
done
printf '%s\n' "$version" > "$target/VERSION"
echo "Skin fixtures of tabletop-kit $version are in $target"
