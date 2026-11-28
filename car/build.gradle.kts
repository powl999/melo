import java.util.Properties

// Fork: "Melo Car", the small app that hands Android Auto's screens to Melo (see MeloRender.kt).
plugins {
    id("com.android.application")
}

val releaseSigningFile = rootProject.file(".signing/melo-release.properties")
val releaseSigning = Properties().apply {
    if (releaseSigningFile.isFile) releaseSigningFile.inputStream().use { load(it) }
}

android {
    namespace = "in.melo.car"
    compileSdk = 37

    defaultConfig {
        applicationId = "in.melo.car"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("meloCarVersionCode").orNull?.toInt() ?: 1
        versionName = providers.gradleProperty("meloCarVersionName").orNull ?: "1.0"
    }
    // Signed with Melo's key: Melo lets only apps with its signature draw its car screens.
    if (releaseSigningFile.isFile) {
        signingConfigs.create("meloRelease") {
            storeFile = rootProject.file(releaseSigning.getProperty("storeFile"))
            storePassword = releaseSigning.getProperty("storePassword")
            keyAlias = releaseSigning.getProperty("keyAlias")
            keyPassword = releaseSigning.getProperty("keyPassword")
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("meloRelease")
        buildTypes.getByName("debug").signingConfig = signingConfigs.getByName("meloRelease")
    }
}

dependencies {
    implementation("androidx.car.app:app:1.7.0")
}
