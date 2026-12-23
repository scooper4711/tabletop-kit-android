#!/usr/bin/env bash
# Tests scripts/release/fetch-bundle.sh with a stand-in for gh, which copies an archive made here: no network, no
# token. Run it from anywhere; it exits 1 when a case fails.
set -euo pipefail

SCRIPT="$(cd "$(dirname "$0")" && pwd)/release/fetch-bundle.sh"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
FAILURES=0

# The stand-in: `gh release download <tag> --repo <repo> --pattern <asset> --dir <folder>`. It notes how it was called.
mkdir "$WORK/bin"
cat > "$WORK/bin/gh" <<'GH'
#!/usr/bin/env bash
echo "$*" >> "$CALLS"
[[ "$STUB" == refuses ]] && { echo "HTTP 401: Bad credentials" >&2; exit 1; }
[[ "$STUB" == empty ]] || cp "$ARCHIVE" "${9}/${7}"
GH
chmod +x "$WORK/bin/gh"
export PATH="$WORK/bin:$PATH" CALLS="$WORK/calls" ARCHIVE="$WORK/bundle.tar.gz" STUB=works GH_TOKEN=made-up-token

digest() { { sha256sum "$1" 2>/dev/null || shasum -a 256 "$1"; } | cut -d' ' -f1; }

# new_case: an empty place to unpack into, a right pin, and no calls
new_case() {
    rm -rf "$WORK/out" "$CALLS"
    : > "$CALLS"
    STUB=works
    printf 'tag=bundle-1.0.0-1\nsha256=%s\n' "$(digest "$ARCHIVE")" > "$WORK/bundle.pin"
}

# fetch [part...]: runs the script; its exit status is in STATUS and what it said in SAID
fetch() {
    STATUS=0
    SAID="$("$SCRIPT" example/bundle bundle.tar.gz "$WORK/bundle.pin" "$WORK/out" "${@:-data/items.json}" 2>&1)" ||
        STATUS=$?
}

check() {
    local name="$1"
    shift
    if "$@"; then echo "ok: $name"; else echo "FAILED: $name (exit $STATUS: $SAID)"; FAILURES=$((FAILURES + 1)); fi
}

refused() { [[ $STATUS -ne 0 && "$SAID" == *"$1"* ]]; }
no_download() { [[ ! -s "$CALLS" ]]; }

mkdir -p "$WORK/content/data"
echo '{"layout": 1}' > "$WORK/content/manifest.json"
echo '["secret-content"]' > "$WORK/content/data/items.json"
tar -czf "$ARCHIVE" -C "$WORK/content" manifest.json data

new_case; fetch
check "a pinned bundle is unpacked" test -f "$WORK/out/data/items.json" -a "$STATUS" -eq 0
check "the release and the asset are the ones asked for" \
    grep -qx "release download bundle-1.0.0-1 --repo example/bundle --pattern bundle.tar.gz --dir .*" "$CALLS"
check "the log names the bundle and nothing in it" test "$SAID" = "Unpacked bundle-1.0.0-1"

echo old > "$WORK/out/old-file"; fetch
check "an earlier bundle is replaced whole" test ! -e "$WORK/out/old-file" -a -f "$WORK/out/data/items.json"

new_case; printf 'tag=bundle-1.0.0-1\nsha256=%064d\n' 0 > "$WORK/bundle.pin"; fetch
check "another SHA-256 is refused" refused "doesn't match the pinned SHA-256"
check "and nothing is unpacked" test ! -e "$WORK/out"

new_case; mkdir "$WORK/out"; echo mine > "$WORK/out/notes.txt"; fetch
check "a folder with something else is refused" refused "isn't an earlier bundle"
check "and kept" test -f "$WORK/out/notes.txt"
check "and nothing is downloaded" no_download

new_case; mkdir -p "$WORK/out/data" "$WORK/out/.git"; touch "$WORK/out/manifest.json" "$WORK/out/data/items.json"; fetch
check "a checkout is refused, whatever is in it" refused "isn't an earlier bundle"
check "and kept" test -d "$WORK/out/.git"

new_case; fetch data/items.json data/icons
check "a missing part is named" refused "bundle-1.0.0-1 has no data/icons"

new_case; STUB=refuses; fetch
check "a failed download stops" refused "is the token still valid?"
check "and unpacks nothing" test ! -e "$WORK/out"

new_case; STUB=empty; fetch
check "a release without the asset stops" refused "has no bundle.tar.gz"

new_case; rm "$WORK/bundle.pin"; fetch
check "no pin file is refused" refused "no bundle has been pinned yet"

for pin in "tag=bundle-1" "sha256=$(digest "$ARCHIVE")" "tag=--help
sha256=$(digest "$ARCHIVE")" "tag=one
tag=two
sha256=$(digest "$ARCHIVE")"; do
    new_case; echo "$pin" > "$WORK/bundle.pin"; fetch
    check "a pin that isn't one tag and one SHA-256 is refused" refused "needs one tag="
    check "and nothing is downloaded" no_download
done

[[ $FAILURES -eq 0 ]] || { echo "$FAILURES failed"; exit 1; }
