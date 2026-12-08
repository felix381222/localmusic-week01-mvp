plugins { id("com.android.application") }

android {
    namespace = "com.example.automediaplayer"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig {
        applicationId = "com.example.automediaplayer"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "com.example.automediaplayer.DeviceIntegrationRunner"
    }
    buildFeatures { viewBinding = true; buildConfig = true }
    // 课程验收用签名。生产发布应在本地配置独立私钥，禁止把私钥提交到仓库。
    buildTypes { getByName("release") { isMinifyEnabled = false; signingConfig = signingConfigs.getByName("debug") } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    testOptions { unitTests.isReturnDefaultValues = true }
    lint { disable += "ObsoleteSdkInt" }
}

dependencies {
    implementation("androidx.annotation:annotation:1.10.0")
    implementation("androidx.core:core:1.19.1")
    implementation("androidx.collection:collection:1.4.2")
    implementation("androidx.recyclerview:recyclerview:1.3.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    testImplementation("junit:junit:4.13.2")
}
