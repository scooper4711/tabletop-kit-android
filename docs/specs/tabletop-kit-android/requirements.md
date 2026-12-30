# tabletop-kit-android requirements

What the Tableside Toolkit's Android apps share. Code moves here when a second app needs it, not before.

## K1. Skins

- **K1.1** `skins` reads tabletop-kit's skin data (`skins.json`, format 1) strictly: an unknown field, kind or
  format version is an error, never ignored, since a field the reader skipped would be drawn wrong.
- **K1.2** Its arithmetic (slices, patches, outlines, shading, contrast, the choice of ink) gives the values
  tabletop-kit's own tests compute. The fixtures are copied from a tabletop-kit release, never edited here.
- **K1.3** `SkinCheck` tells a build what stops it from shipping an art folder: a skins file that can't be read, a
  face the app draws that a skin lacks, a face with something `skin-compose` can't draw, a piece without a picture,
  and whatever the app itself demands (`SkinDemands`). A folder without art makes a Flat app; a release is never
  Flat.
- **K1.4** `skin-compose` draws a face in Jetpack Compose from the pieces in an app's assets (`skins/<name>.png`),
  and sets Material's colors to the face's ink for what is drawn on it.
- **K1.5** The kit names no app. An app's own slots, its texts and what it draws on a face stay in the app.

## K2. Build conventions

- **K2.1** `tabletopkit.kotlin-module` makes a plain Kotlin module: tests on JUnit, shipped code compiled against
  Java 8's library (Android 10 has little more), and `check` failing under 80% of lines or branches.

## K3. Use

- **K3.1** An app takes the kit as a git submodule pinned to a commit, and builds its modules with the app's own
  versions of Kotlin, Compose and the Android Gradle plugin. Nothing is published to a package registry.

## K4. Talking to a site

- **K4.1** `http` sends requests over `https` only; an app has no way to allow anything else. A request with a body goes
  only to the hosts the app names, and follows a redirect only to the same scheme, host and port.
- **K4.2** Every request carries the user agent the app gives. How long a request may take is the app's to say.
- **K4.3** No error and no `toString` shows an address, a header, a field's value or a library's own message.
- **K4.4** A request is sent once for each time the app sends it, over HTTP/2 and HTTP/1.1: also when the site closes a
  connection without an answer, ends the request's stream, answers 408, or answers 503 and says to retry at once.
  Trying again is the app's to do. Only a redirect sends a request on, a body only within K4.1.
- **K4.5** A lost connection is told apart from other failures over HTTP/2 as over HTTP/1.1, so an app can try again.
- **K4.6** A request can delete. It goes only to the hosts that may get a body, and never follows a redirect.
- **K4.7** For each request the app can say how large the answer may be, counted unpacked, and that no redirect is
  followed. An answer that is too large ends in an error of its own, which carries the answer's status, and is never
  held in memory whole.

## K5. Files and accounts

- **K5.1** `files` writes a file whole or not at all. An error about a file never shows a path or a library's own
  message.
- **K5.2** `accounts` keeps an account only sealed, and a file opens only with its own key and for the purpose it was
  sealed for. A file that can't be opened is no account, never an error: the user signs in again.
- **K5.3** The sealed file's layout doesn't change under an app that has one: a file Chronicle Keeper for Android sealed
  before the code moved here opens.
- **K5.4** The app names the file, the key, the purpose and the site; the kit has no default for any of them.
- **K5.5** After a site refused the kept password, only the user's own sign-in sends one, also after a restart, until
  the user signs in or out. A refusal is only an answer the app recognizes as one.
- **K5.6** Without an answer, the kept password is sent at most twice in one run of the app, whatever retries it. After
  that, a button the user presses may send it once more each time. A cancel after the request left counts as sent.
- **K5.7** One sign-in runs at a time, and other callers get its answer. An answer about an account that has changed
  meanwhile is dropped.
- **K5.8** What is stored about a refusal is a yes or a no: never the password or anything made from it.

## K6. The hidden folder in Google Drive

- **K6.1** `drive` lists, reads, adds and removes files in the app's own hidden folder, says whose Drive it is, and
  does nothing else in it. A module that uses it gets no HTTP client along with it.
- **K6.2** Everything goes to `www.googleapis.com`, with the app's name in the user agent and the token in the header.
  No redirect is followed, and every answer has a size limit.
- **K6.3** A failure is one of a fixed set, so an app can tell a full Drive, a refusal, a missing sign-in, no network
  and "ask again later" apart. No error shows an address, a file's name, the token or Google's own words.
- **K6.4** A list that broke off, or that the module can't read, is an error and never a shorter list. A folder with
  more files than the app takes says so.
- **K6.5** What may pass is tried five times in all, with growing waits: too many questions, a fault on Google's side, a
  lost connection. A full Drive, a refusal and a missing network are said at once. A token that Google refuses is
  replaced once; after that only the user can help.
- **K6.6** A device tells whether the folder is still the one it knew. When it was emptied, or is another account's, the
  app pauses until the user decides. Neither ever means that something is deleted on the device.
- **K6.7** Two devices that start at the same moment end up with the same folder, without asking the user.
- **K6.8** A removal takes the app's own files only, and only from the account it was meant for. It can be broken off
  and gone on with later. It leaves a folder alone that another device has started since, and says so.
- **K6.9** No test talks to the real Drive. What Google's pages don't say is marked with a "(?)" in the made-up one.
- **K6.10** The app asks Google for its hidden folder only, never for who the user is. A token is kept in memory, never
  on disk, in a log or in an error. A grant without the folder counts as none. Nothing here opens a window of Google's:
  the user's tap does, in the app.
- **K6.11** The kit's own manifests ask for no permission. What its libraries put in an app's manifest for the Drive
  folder is a list with reasons, and a build with anything else fails.
- **K6.12** A folder object stays with the account it began with. Every new token is asked whose it is before its first
  use, and with another account's token nothing is sent, read or removed: the call says that the account has changed.
