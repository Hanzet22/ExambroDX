plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}
android {
    namespace = "org.exambrodx"
    compileSdk = 36
    ndkVersion = "27.2.12479018"
    defaultConfig {
        applicationId = "org.exambrodx"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a") }
    }
    flavorDimensions += "diagnostics"
    productFlavors {
        create("standard") {
            dimension = "diagnostics"
            buildConfigField("boolean", "FLUTTER_TOOLS_ENABLED", "false")
        }
        create("tools") {
            dimension = "diagnostics"
            buildConfigField("boolean", "FLUTTER_TOOLS_ENABLED", "true")
        }
    }
    sourceSets["tools"].java.srcDir(layout.buildDirectory.dir("generated/source/pigeon/tools/kotlin"))
    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("generated/rustJniLibs"))
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
    buildTypes {
        getByName("debug") {
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

val rustJniLibsDir = layout.buildDirectory.dir("generated/rustJniLibs")
val buildRustPolicy by tasks.registering(Exec::class) {
    val rustProjectDir = rootProject.file("rust-core")
    inputs.files(rootProject.fileTree("rust-core"))
    outputs.dir(rustJniLibsDir)
    workingDir(rustProjectDir)
    environment(
        "ANDROID_NDK_HOME",
        System.getenv("ANDROID_NDK_HOME")
            ?: "${System.getenv("ANDROID_HOME")}/ndk/27.2.12479018"
    )
    commandLine(
        "cargo", "ndk", "-t", "arm64-v8a", "-o", rustJniLibsDir.get().asFile.absolutePath,
        "build", "--release"
    )
}

tasks.named("preBuild").configure { dependsOn(buildRustPolicy) }
tasks.configureEach {
    if (name.startsWith("configureCMake") || name.startsWith("buildCMake")) {
        dependsOn(buildRustPolicy)
    }
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.10.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation(platform("androidx.compose:compose-bom:2025.11.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation("androidx.fragment:fragment:1.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    if (providers.gradleProperty("includeFlutterTools").orNull == "true") {
        add("toolsImplementation", project(":flutter"))
    }
    testImplementation("junit:junit:4.13.2")
}
