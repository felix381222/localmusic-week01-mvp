plugins { id("com.android.application") }
android {
    namespace = "com.example.localmusic.scenario"
    compileSdk = 37
    buildToolsVersion = "37.0.0"
    defaultConfig { applicationId = "com.example.localmusic.scenario"; minSdk = 26; targetSdk = 34; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
