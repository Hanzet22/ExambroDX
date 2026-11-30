plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.chaquo.python")
}
android {
    namespace = "org.exambrodx"
    compileSdk = 36
    defaultConfig {
        applicationId = "org.exambrodx"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += "arm64-v8a"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    testOptions { unitTests.isReturnDefaultValues = true }
}
chaquopy {
    defaultConfig {
        version = "3.13"
        buildPython("python3.13")
        pip {
            options("--extra-index-url", "https://ririv.github.io/py-extra-wheels/")
            install("numpy==2.5.4")
            install("scipy==1.18.1")
            install("pillow==13.0.0")
        }
    }
}
dependencies {
    implementation("androidx.activity:activity-ktx:1.10.1")
    testImplementation("junit:junit:4.13.2")
}
