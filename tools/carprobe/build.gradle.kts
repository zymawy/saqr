plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.3.10"
}
android {
    namespace = "app.saqr.probe"
    compileSdk = 36
    defaultConfig { applicationId = "app.saqr.probe"; minSdk = 34; targetSdk = 34; versionCode = 1; versionName = "1" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    useLibrary("android.car")
}
kotlin { jvmToolchain(17) }
