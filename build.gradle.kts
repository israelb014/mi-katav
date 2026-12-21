plugins {
    id("com.android.application") version "9.4.1" apply false
    // Pins the Kotlin Gradle plugin used by AGP's built-in Kotlin, so it matches the Compose compiler plugin.
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
}
