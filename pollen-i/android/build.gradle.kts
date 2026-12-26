// Versions des outils de compilation (compatibles entre elles). « apply false » : déclarées ici, utilisées dans app/.
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    // KSP : fabrique, à la compilation, le code d'accès à la base de données Room
    id("com.google.devtools.ksp") version "1.9.24-1.0.20" apply false
}
