#!/usr/bin/env bash
# Puts the APK given and its SHA-256 on the draft release v<VERSION> that the release script made with the tag, as
# <name>-<VERSION>-<build>.apk, and titles the release "<title> <VERSION>". Run it from the app repo's root, on the
# tagged commit. Refuses unless that tag is on the commit that was built and the release is still a draft.
# It needs a full clone (`fetch-depth: 0` on a hosted runner): the build number is the count of commits.
#
# Usage: kit/scripts/release/attach-release-apk.sh <apk> <name> <title>
#   e.g. kit/scripts/release/attach-release-apk.sh app-release.apk chronicle-keeper "Chronicle Keeper for Android"
set -euo pipefail

fail() { echo "attach-release-apk: $*" >&2; exit 1; }

[[ $# -eq 3 ]] || fail "usage: $0 <apk> <name> <title>"
APK="$1"
NAME_PREFIX="$2"
TITLE="$3"
[[ -f VERSION ]] || fail "no VERSION here: run it from the app repo's root"
VERSION="$(tr -d '[:space:]' < VERSION)"
BUILD="$(git rev-list --count HEAD)"
TAG="v$VERSION"

# The tag decides the release's commit, so it must be what was built. A tag can't be moved: once it names another
# commit, the way out is a new version.
TAGGED="$(git ls-remote --tags origin "refs/tags/$TAG" "refs/tags/$TAG^{}" | sort -k2 | tail -1 | cut -f1)" ||
    fail "can't ask origin for $TAG"
[[ -n "$TAGGED" ]] || fail "there is no tag $TAG: make the release first, then run this"
[[ "$TAGGED" == "$(git rev-parse HEAD)" ]] ||
    fail "$TAG is on ${TAGGED:0:7}, but this build is of $(git rev-parse --short HEAD): release a new version"

STATE="$(gh release view "$TAG" --json isDraft -q .isDraft)" || fail "there is no release $TAG to attach to"
[[ "$STATE" == "true" ]] || fail "$TAG is published already"

OUTPUT="$(mktemp -d)"
trap 'rm -rf "$OUTPUT"' EXIT
NAME="$NAME_PREFIX-$VERSION-$BUILD.apk"
cp "$APK" "$OUTPUT/$NAME"
(cd "$OUTPUT" && sha256sum "$NAME" > "$NAME.sha256")
gh release upload "$TAG" --clobber "$OUTPUT/$NAME" "$OUTPUT/$NAME.sha256"
gh release edit "$TAG" --title "$TITLE $VERSION" > /dev/null
echo "Attached $NAME to the draft $TAG."
