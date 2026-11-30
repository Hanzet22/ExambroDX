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
    }
    flavorDimensions += "target"
    productFlavors {
        create("device") {
            dimension = "target"
            ndk { abiFilters += "arm64-v8a" }
        }
        create("ci") {
            dimension = "target"
            applicationIdSuffix = ".ci"
            ndk { abiFilters += "x86_64" }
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
            options("--extra-index-url", "https://chaquo.com/pypi-upstream/")
            options("--extra-index-url", "https://ririv.github.io/py-extra-wheels/")
            install("numpy==2.3.2")
            install("pillow==13.0.0")
        }
    }
    productFlavors {
        getByName("ci") {
            pip {
                install("scipy==1.16.1")
            }
        }
    }
}
dependencies {
    implementation("androidx.activity:activity-ktx:1.10.1")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
