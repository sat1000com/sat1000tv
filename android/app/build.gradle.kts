plugins { id("com.android.application") } // AGP 9 compiles Kotlin itself

// Newest 162.x engine at build time. Raise this number with each new Firefox release to get security fixes.
val gecko = "162.+"

android {
    namespace = "site.kazzaz.sitr"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "site.kazzaz.sitr"
        minSdk = 26; targetSdk = 34
        versionCode = 5; versionName = "1.4"
    }
    val ks = file("release.jks")
    signingConfigs {
        create("rel") {
            storeFile = ks; storePassword = System.getenv("KEY_PASS")
            keyAlias = "sat1000"; keyPassword = System.getenv("KEY_PASS")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (ks.exists()) signingConfigs.getByName("rel") else signingConfigs.getByName("debug")
        }
    }
    flavorDimensions += "abi"
    productFlavors {
        create("arm64") { dimension = "abi" }
        create("arm32") { dimension = "abi" }
        create("x64") { dimension = "abi" }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    packaging { jniLibs.useLegacyPackaging = true }
    lint { checkReleaseBuilds = false }
}

// No Google Play Services in this app, not even transitively.
configurations.all { exclude(group = "com.google.android.gms") }

dependencies {
    "arm64Implementation"("org.mozilla.geckoview:geckoview-arm64-v8a:$gecko")
    "arm32Implementation"("org.mozilla.geckoview:geckoview-armeabi-v7a:$gecko")
    "x64Implementation"("org.mozilla.geckoview:geckoview-x86_64:$gecko")
}
