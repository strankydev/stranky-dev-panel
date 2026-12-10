plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "dev.stranky.panel"
    compileSdk = 35
    defaultConfig { applicationId = "dev.stranky.panel"; minSdk = 26; targetSdk = 35; versionCode = 6; versionName = "0.0.1.0b-r5-sso2" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("androidx.biometric:biometric:1.1.0"); implementation("androidx.appcompat:appcompat:1.7.0"); implementation("com.caverock:androidsvg-aar:1.4"); testImplementation("junit:junit:4.13.2") }
