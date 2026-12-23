#!/usr/bin/env bash
# Fetches the bundle that an app's pin file names from its private repository, checks its SHA-256 against the pin
# before unpacking, and unpacks it into the folder given. Needs GH_TOKEN with read access to that repository, so only
# a release job runs it. The log says which bundle it was and never what is in it: a bundle can hold licensed art.
#
# The pin file has two lines, tag=<release tag> and sha256=<64 hex digits>. The parts are the paths the app's build
# needs in the bundle: one that is missing stops the script, since a build that takes files by pattern would ship
# without them. The folder must be new, empty, or an earlier bundle (a manifest.json, every part, and no .git):
# nothing else is replaced.
#
# Usage: kit/scripts/release/fetch-bundle.sh <repository> <asset> <pin file> <folder> <part>...
#   e.g. kit/scripts/release/fetch-bundle.sh example/bundle bundle.tar.gz bundle.pin "$RUNNER_TEMP/bundle" items.json
set -euo pipefail

fail() { echo "fetch-bundle: $*" >&2; exit 1; }

# pinned <key>: the value of "<key>=..." in the pin file
pinned() { sed -n "s/^$1=//p" "$PIN"; }

# missing_part: the first part the folder doesn't have, or nothing
missing_part() {
    local part
    for part in manifest.json "${PARTS[@]}"; do
        [[ -e "$DESTINATION/$part" ]] || { echo "$part"; return; }
    done
}

[[ $# -ge 5 ]] || fail "usage: $0 <repository> <asset> <pin file> <folder> <part>..."
REPO="$1"
ASSET="$2"
PIN="$3"
DESTINATION="$4"
shift 4
PARTS=("$@")

[[ -f "$PIN" ]] || fail "no $PIN: no bundle has been pinned yet"
TAG="$(pinned tag)"
SHA256="$(pinned sha256)"
[[ "$TAG" =~ ^[A-Za-z0-9][A-Za-z0-9._-]*$ && "$SHA256" =~ ^[0-9a-f]{64}$ ]] ||
    fail "$PIN needs one tag= and one sha256= of 64 hex digits"

# A checkout or any other folder is never replaced: checked before anything is downloaded.
if [[ -e "$DESTINATION" ]]; then
    [[ -d "$DESTINATION" ]] || fail "$DESTINATION isn't a folder"
    if [[ -n "$(ls -A "$DESTINATION")" ]]; then
        [[ ! -e "$DESTINATION/.git" && -z "$(missing_part)" ]] ||
            fail "$DESTINATION isn't empty and isn't an earlier bundle: give a new folder"
    fi
fi

DOWNLOAD="$(mktemp -d)"
trap 'rm -rf "$DOWNLOAD"' EXIT
gh release download "$TAG" --repo "$REPO" --pattern "$ASSET" --dir "$DOWNLOAD" ||
    fail "can't download $ASSET of $TAG: is it published, and is the token still valid?"
[[ -f "$DOWNLOAD/$ASSET" ]] || fail "$TAG has no $ASSET"
ACTUAL="$(sha256sum "$DOWNLOAD/$ASSET" 2>/dev/null || shasum -a 256 "$DOWNLOAD/$ASSET")"
[[ "${ACTUAL%% *}" == "$SHA256" ]] || fail "$ASSET of $TAG doesn't match the pinned SHA-256: not unpacked"

rm -rf "$DESTINATION"
mkdir -p "$DESTINATION"
tar -xzf "$DOWNLOAD/$ASSET" -C "$DESTINATION" --no-same-owner
MISSING="$(missing_part)"
[[ -z "$MISSING" ]] || fail "$TAG has no $MISSING"
echo "Unpacked $TAG"
