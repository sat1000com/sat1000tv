plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
val VC = 225   // bump this one number for every release (full and lite)
android {
    namespace = "com.kazzaz.sat1000"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.kazzaz.sat1000"
        minSdk = 23; targetSdk = 34
        versionCode = VC; versionName = "23.7"
    }
    flavorDimensions += "size"
    productFlavors {
        // full: TV + phone (published to users from main)
        create("full") { dimension = "size"; manifestPlaceholders["appLabel"] = "SAT 1000 TV"; ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") } }
        // lite: light phone app, same features, installs next to the full one
        create("lite") {
            dimension = "size"; applicationIdSuffix = ".lite"; versionNameSuffix = "-lite"; versionCode = 1000 + VC
            manifestPlaceholders["appLabel"] = "SAT 1000 Lite"; ndk { abiFilters += listOf("arm64-v8a") }
        }
    }
    val ks = file("release.jks")
    signingConfigs {
        create("rel") {
            storeFile = ks; storePassword = System.getenv("KEY_PASS")
            keyAlias = "sat1000"; keyPassword = System.getenv("KEY_PASS")
        }
    }
    buildTypes { release { isMinifyEnabled = false;  signingConfig = if (ks.exists()) signingConfigs.getByName("rel") else signingConfigs.getByName("debug") } }
    compileOptions { isCoreLibraryDesugaringEnabled = true; sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("io.coil-kt:coil:2.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.media3:media3-exoplayer:1.9.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.9.0")
    implementation("androidx.media3:media3-ui:1.9.0")
    implementation(files("libs/media3-ffmpeg-decoder-mp2.aar"))
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.26.5")
    implementation("com.google.firebase:firebase-messaging:24.1.0")
    implementation("com.google.zxing:core:3.5.3")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
}
