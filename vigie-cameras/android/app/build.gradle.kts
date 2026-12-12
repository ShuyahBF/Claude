// Fabrication de l'application Android « Vigie » (coquille qui affiche le site de la passerelle Vigie).
// Pour un développeur WinDev : c'est la « configuration de projet » : identifiant, version, signature et bibliothèques.

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    // Nom du paquet du code Kotlin (dossier java/com/ouoba/vigie)
    namespace = "com.ouoba.vigie"
    // Version d'Android utilisée pour compiler : Android 15 (API 35)
    compileSdk = 35

    defaultConfig {
        // Identifiant unique de l'application sur le téléphone et dans ShuyahStore
        applicationId = "com.ouoba.vigie"
        // Fonctionne à partir d'Android 7.0 (API 24) ; prévue pour Android 15 (API 35)
        minSdk = 24
        targetSdk = 35
        // versionCode : nombre entier qui DOIT augmenter de 1 à chaque APK livré ;
        // versionName : numéro affiché à l'utilisateur (et rendu au site par window.VigieAndroid.versionApplication())
        versionCode = 5
        versionName = "2.0.0"
        // Seulement les processeurs ARM (tous les téléphones et tablettes Android courants) : sans cela, les bibliothèques natives
        // du repérage des visages seraient embarquées aussi pour les processeurs de PC (x86), et l'application pèserait le double.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    // ------------------------------------------------------------------------------------------
    // Signature de la version de publication.
    // AUCUNE clé ni mot de passe dans le dépôt : les 4 valeurs sont lues dans des variables
    // d'environnement (ou des propriétés Gradle -P…) :
    //   ANDROID_KEYSTORE_FILE     : chemin du fichier de clés (clé PERMANENTE de ShuyahStore, .p12 ou .jks)
    //   ANDROID_KEYSTORE_PASSWORD : mot de passe du fichier de clés
    //   ANDROID_KEY_ALIAS         : nom de la clé dans le fichier
    //   ANDROID_KEY_PASSWORD      : mot de passe de la clé
    // Si l'une d'elles manque (ou si le fichier est introuvable), l'APK de release est produit NON signé :
    // il sert alors seulement à vérifier que la compilation passe ; il ne s'installe pas et ne se livre pas.
    // Il n'existe volontairement AUCUNE option pour signer avec une clé de test.
    // ------------------------------------------------------------------------------------------
    // Lit une valeur : propriété Gradle d'abord, sinon variable d'environnement ; null si vide.
    fun valeurSignature(nom: String): String? =
        ((project.findProperty(nom) as String?) ?: System.getenv(nom))?.takeIf { it.isNotBlank() }

    val cheminCle = valeurSignature("ANDROID_KEYSTORE_FILE")
    val motDePasseFichier = valeurSignature("ANDROID_KEYSTORE_PASSWORD")
    val aliasCle = valeurSignature("ANDROID_KEY_ALIAS")
    val motDePasseCle = valeurSignature("ANDROID_KEY_PASSWORD")
    // Signature possible seulement si les 4 valeurs existent ET que le fichier est bien présent
    val signatureDisponible = cheminCle != null && file(cheminCle).exists() &&
        motDePasseFichier != null && aliasCle != null && motDePasseCle != null

    signingConfigs {
        if (signatureDisponible) {
            create("release") {
                storeFile = file(cheminCle!!)
                storePassword = motDePasseFichier
                keyAlias = aliasCle
                keyPassword = motDePasseCle
            }
        }
    }

    buildTypes {
        release {
            // R8 : réduit le code (application plus légère) ; proguard-rules.pro protège le pont JavaScript
            isMinifyEnabled = true
            // Supprime aussi les ressources inutilisées
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signature appliquée uniquement si les 4 valeurs ont été fournies
            if (signatureDisponible) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        // Fabrique la classe BuildConfig (elle contient VERSION_NAME, lue par le pont JavaScript)
        buildConfig = true
    }

    // Java 17 pour le code Java et Kotlin
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// Bibliothèques utilisées (peu nombreuses : l'application est une simple coquille, sans Compose)
dependencies {
    // Raccourcis Kotlin pour Android
    implementation("androidx.core:core-ktx:1.13.1")
    // Écrans classiques (AppCompatActivity) compatibles avec les anciens Android
    implementation("androidx.appcompat:appcompat:1.7.0")
    // Composants Material : champ de saisie avec pictogramme et aide, boutons avec pictogramme
    implementation("com.google.android.material:material:1.12.0")
    // CameraX (mode caméra : le téléphone filme et envoie les images à la passerelle)
    // core = base ; camera2 = pilote des caméras ; lifecycle = arrêt/reprise automatiques avec l'écran ; view = aperçu (PreviewView)
    implementation("androidx.camera:camera-core:1.3.4")
    implementation("androidx.camera:camera-camera2:1.3.4")
    implementation("androidx.camera:camera-lifecycle:1.3.4")
    implementation("androidx.camera:camera-view:1.3.4")
    // LifecycleService : service Android qui possède un « cycle de vie » ; il permet à CameraX de lier la caméra au SERVICE
    // d'envoi (EnvoiCameraService), donc de continuer à filmer écran éteint, application en arrière-plan.
    implementation("androidx.lifecycle:lifecycle-service:2.8.7")
    // WebViewAssetLoader : affiche en https://appassets.androidplatform.net/ les fichiers du « mode découverte » embarqués
    // dans l'application (dossier assets/demo), sans jamais ouvrir de fichier « file:// ».
    implementation("androidx.webkit:webkit:1.11.0")
    // Mode autonome — lecteur vidéo d'Android (Media3 / ExoPlayer) : flux RTSP des caméras IP et flux HLS
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    // Mode autonome — repérage des visages SUR le téléphone (modèle inclus dans l'application : aucune image envoyée)
    implementation("com.google.mlkit:face-detection:16.1.7")
    // Tests des calculs purs (règles du stockage) : gradle :app:testDebugUnitTest
    testImplementation("junit:junit:4.13.2")
}

// ---------------------------------------------------------------------------------------------
// Avertissement « mode découverte absent ».
// Le site du mode découverte (données fictives, sans passerelle) est GÉNÉRÉ côté site puis copié dans
// app/src/main/assets/demo/ (ce dossier n'est pas dans le dépôt). S'il manque, la compilation RÉUSSIT quand même,
// mais l'application affichera « mode découverte non inclus » : cette tâche prévient le développeur avant la compilation.
// ---------------------------------------------------------------------------------------------
val verifierModeDecouverte by tasks.registering {
    // Fichier d'entrée du mode découverte (capturé ici : la tâche ne dépend pas de l'objet « project » à l'exécution)
    val pageDecouverte = layout.projectDirectory.file("src/main/assets/autonome/index.html").asFile
    // Toujours exécutée (jamais « à jour »), pour que l'avertissement s'affiche à chaque compilation
    outputs.upToDateWhen { false }
    doLast {
        if (!pageDecouverte.exists()) {
            logger.warn(
                "ATTENTION : le site du mode autonome n'est pas inclus (src/main/assets/autonome/index.html est absent). " +
                    "Construisez-le : cd site && npm run construire-android"
            )
        }
    }
}
// Lancée avant toute compilation de l'application
tasks.named("preBuild") { dependsOn(verifierModeDecouverte) }
