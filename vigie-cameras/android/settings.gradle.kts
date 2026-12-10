// Réglages généraux du projet Gradle « Vigie ».
// Pour un développeur WinDev : c'est l'équivalent de la description du projet (son nom, ses modules et l'endroit où télécharger les bibliothèques).

// Où Gradle télécharge ses propres extensions (le « plugin » Android, Kotlin…)
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

// Où Gradle télécharge les bibliothèques de l'application (AppCompat, Material…)
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// Nom du projet et liste de ses modules (un seul : l'application)
rootProject.name = "Vigie"
include(":app")
