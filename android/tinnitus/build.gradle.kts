plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.kazzaz.tinnitus"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.kazzaz.tinnitus"
        minSdk = 23; targetSdk = 34
        versionCode = 1; versionName = "1.0"
    }
    val ks = file("../app/release.jks")
    signingConfigs {
        create("rel") {
            storeFile = ks; storePassword = System.getenv("KEY_PASS")
            keyAlias = "sat1000"; keyPassword = System.getenv("KEY_PASS")
        }
    }
    buildTypes { release { isMinifyEnabled = false; signingConfig = if (ks.exists()) signingConfigs.getByName("rel") else signingConfigs.getByName("debug") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("androidx.core:core-ktx:1.13.1") }
