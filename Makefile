# tabletop-kit-android. The JDK and the Android SDK are Homebrew's (openjdk@21, android-commandlinetools).
export JAVA_HOME ?= /opt/homebrew/opt/openjdk@21
export ANDROID_HOME ?= /opt/homebrew/share/android-commandlinetools

.PHONY: test check clean

test: ## The skins' tests, on this machine (no emulator)
	./gradlew :kit-skins:test

check: ## What CI runs: tests, coverage, code limits, Lint and a build of the Compose library
	./gradlew :kit-skins:check :kit-skin-compose:codeLimits :kit-skin-compose:lintDebug :kit-skin-compose:assembleDebug

clean:
	./gradlew clean
