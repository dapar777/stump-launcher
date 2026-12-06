plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "cz.stumplabs.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "cz.stumplabs.launcher"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "0.1.1"
    }

    // Vlastní klíč, aby šly nové verze instalovat přes staré (soukromé repo, jen pro rodinu)
    signingConfigs {
        create("stump") {
            storeFile = file("stump.keystore")
            storePassword = "stumplabs"
            keyAlias = "stump"
            keyPassword = "stumplabs"
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("stump")
        }
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("stump")
        }
    }

    // Výstupní APK podle názvu aplikace a verze
    applicationVariants.all {
        val variant = this
        outputs.all {
            (this as com.android.build.gradle.internal.api.BaseVariantOutputImpl).outputFileName =
                "Stump-Launcher-v${variant.versionName}.apk"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}
