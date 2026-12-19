#!/usr/bin/env bash
# Fails unless the APK given is signed by exactly one key, the one the pin file names (its certificate's SHA-256, in
# lower case without colons). Android updates an installed app only from the same key: a release signed by another
# can't go out.
#
# Usage: kit/scripts/release/check-release-signer.sh <apk> <release-key.sha256>
set -euo pipefail

fail() { echo "check-release-signer: $*" >&2; exit 1; }

[[ $# -eq 2 ]] || fail "usage: $0 <apk> <release-key.sha256>"
APK="$1"
PIN="$2"
[[ -f "$PIN" ]] || fail "no $PIN: pin the release key's certificate first"
APKSIGNER="$(find "${ANDROID_HOME:?}/build-tools" -name apksigner -type f | sort -V | tail -1)"
[[ -n "$APKSIGNER" ]] || fail "no apksigner under $ANDROID_HOME/build-tools"

# apksigner 36 and 37 print "Signer #1 certificate SHA-256 digest: …", 38 one line per scheme ("V2 Signer:
# certificate SHA-256 digest: …"); every version prints the count with -v.
REPORT="$("$APKSIGNER" verify -v --print-certs "$APK")"
COUNT="$(sed -n 's/^Number of signers: //p' <<<"$REPORT")"
[[ "$COUNT" == "1" ]] || fail "$APK has ${COUNT:-an unknown number of} signers, not exactly one"
DIGESTS="$(sed -n 's/^.*[Ss]igner.* certificate SHA-256 digest: //p' <<<"$REPORT" | sort -u)"
[[ -n "$DIGESTS" && "$(wc -l <<<"$DIGESTS")" -eq 1 ]] || fail "$APK's signer has not exactly one certificate digest"
[[ "$DIGESTS" == "$(tr -d '[:space:]' < "$PIN")" ]] || fail "$APK is signed by $DIGESTS, not the pinned release key"
echo "Signed by the pinned release key."
