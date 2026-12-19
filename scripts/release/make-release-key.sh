#!/usr/bin/env bash
# Makes the key that signs every release of an Android app, once. Android installs an update only when it is
# signed with the same key as the installed app: a lost key means nobody's copy can ever be updated, so back it up.
#
# The caller names all three, and there are no defaults: KEYSTORE is where the keystore goes (a folder the script makes
# for it gets mode 700), SERVICE names the keychain item and ALIAS the key in the keystore. Its password, made at
# random, goes to the login keychain, where `make release` reads it, and to a file beside the keystore (mode 600), so
# a backup of the folder holds both. Neither is printed. It refuses to replace a keystore or a password that exists.
# Give a trial run with a throwaway KEYSTORE a SERVICE of its own too.
#
# Usage: KEYSTORE=.../<app>.p12 SERVICE=<app>-release ALIAS=<alias> kit/scripts/release/make-release-key.sh
set -euo pipefail

KEYSTORE="${KEYSTORE:?name the keystore file, ending in .p12}"
PASSWORD_FILE="${KEYSTORE%.p12}.password"
SERVICE="${SERVICE:?name the keychain item for the password}"
ALIAS="${ALIAS:?name the key in the keystore}"
KEYTOOL="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}/bin/keytool"

fail() { echo "make-release-key: $*" >&2; exit 1; }

[[ "$KEYSTORE" == *.p12 ]] || fail "KEYSTORE must end in .p12"
[[ -e "$KEYSTORE" ]] && fail "$KEYSTORE exists: a release key is never replaced"
[[ -e "$PASSWORD_FILE" ]] && fail "$PASSWORD_FILE exists: a release key's password is never replaced"
security find-generic-password -s "$SERVICE" >/dev/null 2>&1 && fail "the keychain already holds $SERVICE"

RELEASE_KEYSTORE_PASSWORD="$(openssl rand -base64 32 | tr -d '/+=' | cut -c1-32)"
export RELEASE_KEYSTORE_PASSWORD

FOLDER="$(dirname "$KEYSTORE")"
# Before the keychain, where a failure makes nothing; only a folder made here gets mode 700.
if [[ ! -d "$FOLDER" ]]; then
    { mkdir -p "$(dirname "$FOLDER")" && mkdir -m 700 "$FOLDER"; } || fail "making $FOLDER failed; nothing was made"
fi

# The password is stored first: a keystore whose password was never kept could never be opened.
# Through security's own prompt, so the password never shows on a command line.
printf 'add-generic-password -s %s -a %s -w %s\n' "$SERVICE" "$ALIAS" "$RELEASE_KEYSTORE_PASSWORD" | security -i \
    || fail "the keychain refused the password; nothing was made"
[[ "$(security find-generic-password -s "$SERVICE" -w)" == "$RELEASE_KEYSTORE_PASSWORD" ]] \
    || fail "the keychain's $SERVICE doesn't read back as stored: delete it and run this again"

umask 077
# printf is the shell's own: the password reaches the file through a redirect, never a command line.
if ! printf '%s\n' "$RELEASE_KEYSTORE_PASSWORD" > "$PASSWORD_FILE" \
    || [[ "$(cat "$PASSWORD_FILE")" != "$RELEASE_KEYSTORE_PASSWORD" ]]; then
    rm -f "$PASSWORD_FILE"
    security delete-generic-password -s "$SERVICE" >/dev/null
    fail "writing $PASSWORD_FILE failed; the keychain item was removed and nothing was made"
fi

if ! "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -storetype PKCS12 -alias "$ALIAS" \
    -keyalg RSA -keysize 4096 -validity 36500 \
    -dname "CN=Tableside Toolkit, O=Tableside Toolkit" \
    -storepass:env RELEASE_KEYSTORE_PASSWORD -keypass:env RELEASE_KEYSTORE_PASSWORD; then
    rm -f "$KEYSTORE" "$PASSWORD_FILE"
    security delete-generic-password -s "$SERVICE" >/dev/null
    fail "keytool failed; the keychain item, the password file and any partial keystore were removed"
fi

echo "Made $KEYSTORE; its password is in $PASSWORD_FILE and in the login keychain as $SERVICE."
echo "Back up $FOLDER before anyone installs a build signed with this key."
echo "Pin the certificate in release-key.sha256 (the SHA256 line below, without colons, in lower case):"
"$KEYTOOL" -list -v -keystore "$KEYSTORE" -storepass:env RELEASE_KEYSTORE_PASSWORD | grep "SHA256:"
