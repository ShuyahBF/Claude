// Description du projet Gradle « Pollen-i Télé » (application Android TV : la télé de Pollen-i dans le lanceur).
pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "Pollen-i-Tele"
include(":app")
