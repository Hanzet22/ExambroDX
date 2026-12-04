buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        // Match the Kotlin metadata version required by the resolved AndroidX 1.19.x graph.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")
    }
}

plugins {
    id("com.android.application") version "9.1.1" apply false
    id("com.android.library") version "9.1.1" apply false
}
