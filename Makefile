# tabletop-kit-android. The JDK and the Android SDK are Homebrew's (openjdk@21, android-commandlinetools).
export JAVA_HOME ?= /opt/homebrew/opt/openjdk@21
export ANDROID_HOME ?= /opt/homebrew/share/android-commandlinetools

.PHONY: test check limits hooks code-lines clean

test: ## The plain Kotlin modules' tests, on this machine (no emulator)
	./gradlew :kit-skins:test :kit-http:test :kit-files:test :kit-accounts:test :kit-drive:test \
		:kit-accounts-android:testDebugUnitTest :kit-drive-android:testDebugUnitTest

check: code-lines ## What CI runs: tests, coverage, code limits, Lint and a build of the Android libraries
	ruby scripts/test-code-lines.rb
	scripts/test-fetch-bundle.sh
	./gradlew :kit-skins:check :kit-http:check :kit-files:check :kit-accounts:check :kit-drive:check \
		:kit-skin-compose:codeLimits :kit-skin-compose:lintDebug :kit-skin-compose:assembleDebug \
		:kit-about-compose:codeLimits :kit-about-compose:lintDebug :kit-about-compose:assembleDebug \
		:kit-accounts-android:codeLimits :kit-accounts-android:testDebugUnitTest :kit-accounts-android:lintDebug \
		:kit-accounts-android:assembleDebug :kit-accounts-android:assembleDebugAndroidTest \
		:kit-drive-android:check :kit-drive-android:assembleDebug :drive-android-app:check :drive-android-app:assembleRelease

limits: ## The code limits (the Swift repos' SwiftLint limits) of every module, as the pre-commit hook runs them
	./gradlew --quiet :kit-skins:codeLimits :kit-skin-compose:codeLimits :kit-about-compose:codeLimits \
		:kit-http:codeLimits :kit-files:codeLimits :kit-accounts:codeLimits :kit-accounts-android:codeLimits \
		:kit-drive:codeLimits :kit-drive-android:codeLimits

hooks: ## Use the repo's git hooks (.githooks): before a commit with Kotlin in it, `make limits`
	git config core.hooksPath .githooks

code-lines: ## Each module's lines of code; fails when one is over 5,000
	ruby scripts/code-lines.rb --ext kt --module skins=skins/src/main --module skin-compose=skin-compose/src/main \
		--module about-compose=about-compose/src/main --module http=http/src/main --module files=files/src/main \
		--module accounts=accounts/src/main --module accounts-android=accounts-android/src/main \
		--module drive=drive/src/main --module drive-android=drive-android/src/main \
		--module build-logic=build-logic/src/main

clean:
	./gradlew clean
