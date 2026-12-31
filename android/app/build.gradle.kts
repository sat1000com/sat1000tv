plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "site.kazzaz.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "site.kazzaz.app"
        minSdk = 23; targetSdk = 36
        versionCode = 63 + ((findProperty("bump") as String?)?.toInt() ?: 0); versionName = "4.18.0"
        resourceConfigurations += listOf("ar", "tr", "en")
    }
    // مفتاح بلدنا المستقل، وإلى أن يُضاف إلى أسرار المستودع نوقّع بالمفتاح القديم حتى تبقى التحديثات تعمل
    val own = file("baladna.jks"); val ks = if (own.exists()) own else file("release.jks")
    val pass = System.getenv(if (own.exists()) "BALADNA_KEY_PASS" else "KEY_PASS")
    signingConfigs {
        create("rel") {
            storeFile = ks; storePassword = pass
            keyAlias = if (own.exists()) "baladna" else "sat1000"; keyPassword = pass
        }
    }
    // site: من الموقع مع تحديث داخلي. play: لمتجر Google Play بدون تحديث داخلي
    flavorDimensions += "shop"
    productFlavors { create("site") { dimension = "shop"; buildConfigField("boolean", "SELF_UPDATE", "true") }; create("play") { dimension = "shop"; buildConfigField("boolean", "SELF_UPDATE", "false") } }
    buildTypes {
        release {
            isMinifyEnabled = true; isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "BASE", "\"https://kazzaz.site/\""); buildConfigField("String", "UPDATE_URL", "\"https://github.com/sat1000com/sat1000tv/releases/download/baladna-native/version.json\"")
            signingConfig = if (ks.exists()) signingConfigs.getByName("rel") else signingConfigs.getByName("debug")
        }
        // نسخة الاختبار تتصل بخادم تجريبي داخل بيئة البناء، لا بالموقع الحقيقي
        debug { isMinifyEnabled = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro"); applicationIdSuffix = ".test"; buildConfigField("String", "BASE", "\"http://10.0.2.2:8080/\""); buildConfigField("String", "UPDATE_URL", "\"http://10.0.2.2:8080/upd/version.json\"") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.material.ExperimentalMaterialApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi")
    }
    packaging { resources.excludes += setOf("DebugProbesKt.bin", "META-INF/*.version", "META-INF/README.md", "META-INF/**/LICENSE*", "kotlin-tooling-metadata.json") }
    buildFeatures { buildConfig = true; compose = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    lint { checkReleaseBuilds = false; abortOnError = false }
    testOptions { unitTests.isReturnDefaultValues = true }
}
dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material:material")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.browser:browser:1.8.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.17.2")
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("io.coil-kt:coil-svg:2.6.0")
    testImplementation("junit:junit:4.13.2"); testImplementation("org.json:json:20240303")
}
