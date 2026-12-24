pluginManagement {
    repositories {
        google()
        // Googles Spiegel von Maven Central zuerst: Central weist GitHub oft wegen zu vieler Anfragen ab (429)
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Googles Spiegel von Maven Central zuerst: Central weist GitHub oft wegen zu vieler Anfragen ab (429)
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
rootProject.name = "Pendia"
include(":app")
