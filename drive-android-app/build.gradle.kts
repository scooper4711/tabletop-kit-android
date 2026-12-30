// Not an app for anybody, and never shipped: it shows what `drive-android` and Google's library bring into an app's
// manifest, which the library's own build doesn't, and that the shrinker takes them.
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.scooper4711.tabletopkit.drive.android.app"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "keep.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":kit-drive-android"))
}

/**
 * What the kit and its libraries may put in an app's manifest, each with its reason. A new version of a library that
 * brings something else fails here, and somebody reads it before it's allowed.
 */
val allowed = mapOf(
    "uses-permission android.permission.INTERNET" to
        "OkHttp's own, through `http`. An app says so beside its privacy text.",
    "activity com.google.android.gms.auth.api.signin.internal.SignInHubActivity" to
        "Google's older sign-in, not used here. Stays until signing in was seen to work without it.",
    "service com.google.android.gms.auth.api.signin.RevocationBoundService, exported to holders of " +
        "com.google.android.gms.auth.api.signin.permission.REVOCATION_NOTIFICATION" to
        "Google's older sign-in, not used here. Only Google's services hold that permission. Stays as the one above.",
    "activity com.google.android.gms.common.api.GoogleApiActivity" to
        "Google's: shows its windows about its services.",
    "provider androidx.startup.InitializationProvider" to
        "OkHttp's start. Apps with Compose have it already.",
)

/**
 * Holds an app's merged manifest to a list: its permissions, its parts with who may call them, and which other apps it
 * may see.
 */
abstract class CheckManifest : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val manifest: RegularFileProperty

    @get:Input
    abstract val agreed: SetProperty<String>

    @TaskAction
    fun check() {
        val tags = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(manifest.get().asFile).getElementsByTagName("*")
        val found = (0 until tags.length).map { tags.item(it) as org.w3c.dom.Element }
            .filter { it.tagName in HELD }
            .map(::line).toSet()
        val wanted = agreed.get()
        check(found == wanted) { "In the manifest, not agreed on: ${found - wanted}; gone: ${wanted - found}" }
    }

    private fun line(tag: org.w3c.dom.Element): String = when (tag.tagName) {
        "queries" -> "queries " + tag.textOfParts()
        else -> "${tag.tagName} ${tag.of("name")}${callers(tag)}"
    }

    /** What an app asks to see: packages, providers, and the actions of intents. */
    private fun org.w3c.dom.Element.textOfParts(): String {
        val parts = getElementsByTagName("*")
        return (0 until parts.length).map { parts.item(it) as org.w3c.dom.Element }
            .map { "${it.tagName} ${it.of("name")}${it.of("authorities")}".trim() }.sorted().joinToString()
    }

    private fun callers(tag: org.w3c.dom.Element): String = when {
        tag.of("exported") != "true" -> ""
        tag.of("permission").isEmpty() -> ", exported to everybody"
        else -> ", exported to holders of ${tag.of("permission")}"
    }

    private fun org.w3c.dom.Element.of(name: String): String = getAttribute("android:$name")

    private companion object {
        val HELD = setOf(
            "uses-permission", "uses-permission-sdk-23", "permission", "queries",
            "activity", "activity-alias", "service", "receiver", "provider",
        )
    }
}

// Each variant: a library may bring something for debug builds only.
androidComponents.onVariants { variant ->
    val name = variant.name.replaceFirstChar { it.uppercase() }
    val checked = tasks.register<CheckManifest>("hold${name}Manifest") {
        description = "Fails when a library brings a permission or a part that nobody has agreed on."
        manifest = variant.artifacts.get(com.android.build.api.artifact.SingleArtifact.MERGED_MANIFEST)
        agreed = allowed.keys
    }
    tasks.named("check") { dependsOn(checked) }
}
