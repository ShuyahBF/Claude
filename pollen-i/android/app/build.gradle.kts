// Configuration de l'application Pollen-i : identifiant, version, signature et bibliothèques.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ouoba.polleni"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ouoba.polleni"
        // Android 8.0 au minimum (dates modernes et canaux de notification)
        minSdk = 26
        targetSdk = 35
        // versionCode : +1 à chaque APK livré
        versionCode = 1
        versionName = "1.0.0"
    }

    // Signature avec la clé PERMANENTE de ShuyahStore, lue dans des variables d'environnement.
    // Aucune clé dans le dépôt. Sans elles, l'APK de release n'est pas signé (simple vérification de compilation).
    fun secret(nom: String): String? = System.getenv(nom)?.takeIf { it.isNotBlank() }
    val cle = secret("ANDROID_KEYSTORE_FILE")?.takeIf { file(it).exists() }
    if (cle != null) {
        signingConfigs.create("release") {
            storeFile = file(cle)
            storePassword = secret("ANDROID_KEYSTORE_PASSWORD")
            keyAlias = secret("ANDROID_KEY_ALIAS")
            keyPassword = secret("ANDROID_KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (cle != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

// Peu de bibliothèques : l'application affiche le site de Pollen-i (dossier assets/site)
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.fragment:fragment-ktx:1.8.1")
    // Empreinte digitale / visage (la biométrie ne quitte jamais le téléphone)
    implementation("androidx.biometric:biometric:1.1.0")
    // Sert les fichiers embarqués sous une adresse https locale
    implementation("androidx.webkit:webkit:1.11.0")
}

// Sans le site embarqué, l'APK serait vide : la compilation s'arrête avec la marche à suivre
tasks.named("preBuild") {
    doFirst {
        check(file("src/main/assets/site/index.html").exists()) { "Construisez d'abord le site : cd ../web && npm run construire-android" }
    }
}
