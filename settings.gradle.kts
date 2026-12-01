pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    val flutterStorageUrl = System.getenv("FLUTTER_STORAGE_BASE_URL") ?: "https://storage.googleapis.com"
    repositories {
        google()
        mavenCentral()
        maven("$flutterStorageUrl/download.flutter.io")
    }
}
rootProject.name = "ExambroDX"
include(":app")

val flutterInclude = file("flutter_module/.android/include_flutter.groovy")
if (!flutterInclude.isFile) {
    throw GradleException(
        "Flutter Add-to-App module is not bootstrapped. Run: bash scripts/bootstrap_flutter_module.sh"
    )
}
apply(from = flutterInclude)
