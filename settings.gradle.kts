pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    val flutterStorageUrl = System.getenv("FLUTTER_STORAGE_BASE_URL") ?: "https://storage.googleapis.com"
    repositories {
        google()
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
