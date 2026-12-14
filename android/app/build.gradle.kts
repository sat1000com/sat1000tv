plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "site.kazzaz.dardasha"
    compileSdk = 35
    defaultConfig {
        applicationId = "site.kazzaz.dardasha.test"
        minSdk = 24; targetSdk = 34
        versionCode = 11; versionName = "4.1-test"
    }
    val ks = file("release.jks")
    signingConfigs {
        create("rel") {
            storeFile = ks; storePassword = System.getenv("KEY_PASS")
            keyAlias = "sat1000"; keyPassword = System.getenv("KEY_PASS")
        }
    }
    buildTypes { release { isMinifyEnabled = false; signingConfig = if (ks.exists()) signingConfigs.getByName("rel") else signingConfigs.getByName("debug") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
}
dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("io.livekit:livekit-android:2.32.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("com.google.android.material:material:1.12.0")
}
