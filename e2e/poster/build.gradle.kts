// Test-only app that posts fake WhatsApp / Gmail / other notifications on an emulator.
// Each flavor uses the real package name, because the rules key on the posting package.
plugins { id("com.android.application") }

android {
    namespace = "e2e.poster"
    compileSdk = 37
    defaultConfig { minSdk = 26; targetSdk = 37; versionCode = 1; versionName = "1" }
    flavorDimensions += "pkg"
    productFlavors {
        create("wa") { dimension = "pkg"; applicationId = "com.whatsapp" }
        create("gm") { dimension = "pkg"; applicationId = "com.google.android.gm" }
        create("other") { dimension = "pkg"; applicationId = "e2e.other.shop" }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies { implementation("androidx.core:core-ktx:1.16.0") }
