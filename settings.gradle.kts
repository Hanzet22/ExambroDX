pluginManagement {
    // AGP implementation artifacts are hosted in Google's Maven repository.
    // Resolve Android plugin IDs directly to the implementation module instead
    // of relying on the separate plugin-marker artifact.
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.android.application" ||
                requested.id.id == "com.android.library"
            ) {
                useModule("com.android.tools.build:gradle:${requested.version}")
            }
        }
    }
    repositories {
        google()
        gradlePluginPortal()
        // Google-hosted Maven Central mirror provides a fallback path when
        // repo.maven.apache.org is rate-limited by shared GitHub runners.
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    val flutterStorageUrl = System.getenv("FLUTTER_STORAGE_BASE_URL") ?: "https://storage.googleapis.com"
    repositories {
        google()
        // Prefer Google's mirror of Maven Central to reduce transient HTTP 429s.
        maven {
            url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        mavenCentral()
        maven("https://maven.mozilla.org/maven2/")
        maven("$flutterStorageUrl/download.flutter.io")
    }
}
rootProject.name = "ExambroDX"
include(":app", ":crash-recovery")

if (providers.gradleProperty("includeFlutterTools").orNull == "true") {
    val flutterInclude = settingsDir.resolve("flutter_module/.android/include_flutter.groovy")
    if (!flutterInclude.isFile) {
        throw GradleException(
            "Flutter Add-to-App include script is missing at: ${flutterInclude.absolutePath}. " +
                "Run scripts/bootstrap_flutter_module.sh and verify the generated .android directory."
        )
    }
    apply(from = flutterInclude)
}
