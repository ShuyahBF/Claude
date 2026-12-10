// Versions des outils de compilation, communes à tout le projet.
// Couples vérifiés compatibles entre eux (les mêmes que l'application auRor) :
//   - Android Gradle Plugin 8.7.3 : gère compileSdk / targetSdk 35 ; exige Gradle 8.9 au minimum et Java 17 ;
//   - Kotlin 1.9.24.
// « apply false » : la version est seulement déclarée ici ; c'est app/build.gradle.kts qui l'utilise.
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
}
