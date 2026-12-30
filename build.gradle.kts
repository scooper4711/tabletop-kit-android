// The convention plugins in build-logic compile against these plugins and take them from here: an app that uses
// the kit declares the same ones in its own root build, in its own versions.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
