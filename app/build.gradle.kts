plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

fun env(name: String, def: String = "") = System.getenv(name)?.takeIf { it.isNotBlank() } ?: def

// CI passes the next version (computed from the last v* tag). versionCode is derived from it.
val appVersion = env("MIKATAV_VERSION", "1.0.0")
val vParts = appVersion.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 } + listOf(0, 0, 0)
val appVersionCode = maxOf(1, vParts[0] * 10000 + vParts[1] * 100 + vParts[2])

android {
    namespace = "com.ibfix.mikatav"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.ibfix.mikatav"
        minSdk = 26
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersion
        buildConfigField("String", "DOWNLOAD_PAGE", "\"https://israelb014.github.io/mi-katav/\"")
    }
    signingConfigs {
        create("release") {
            val ks = env("ANDROID_KEYSTORE_PATH")
            if (ks.isNotEmpty()) {
                storeFile = file(ks)
                storePassword = env("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = env("ANDROID_KEY_ALIAS", "mikatav")
                keyPassword = env("ANDROID_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (env("ANDROID_KEYSTORE_PATH").isNotEmpty()) signingConfigs.getByName("release")
            else signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging { resources { excludes += listOf("/META-INF/{AL2.0,LGPL2.1}") } }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.12.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    // Activity Recognition Transition API (drive start for the glasses reminder). No location permission is used.
    implementation("com.google.android.gms:play-services-location:21.4.0")
    testImplementation("junit:junit:4.13.2")
}
