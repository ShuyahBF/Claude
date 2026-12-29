// Configuration de l'application Pollen-i : identifiant, version, signature et bibliothèques.
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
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
        versionCode = 56
        versionName = "1.48.0"
        // Adresse du serveur de suivi (dépôt Emergent, backend/pollen_i, servi par SAWALI sous /pollen-i)
        // Date et heure de fabrication de l'APK (heure du Burkina Faso = UTC), affichées avec la version
        buildConfigField("String", "DEPLOYE_LE", "\"${LocalDateTime.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))}\"")
        buildConfigField("String", "API_SUIVI", "\"https://api.sawalismartsystems.com/pollen-i\"")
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (cle != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures { compose = true
        buildConfig = true }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }
    // Les tests dessinent les écrans sur le PC : ils ont besoin des ressources de l'application
    // Chaque fichier de tests a sa propre machine Java : la base et les réglages gardés en mémoire par un test
    // ne passent plus au suivant (sinon les essais d'écrans bloquaient selon l'ordre d'exécution)
    testOptions { unitTests.isIncludeAndroidResources = true; unitTests.all { it.forkEvery = 1 } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // Jetpack Compose : les écrans sont décrits en code
    val bom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(bom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    // Empreinte digitale / visage (la biométrie ne quitte jamais le téléphone)
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.1")
    // Orientation des photos (l'appareil photo note le sens dans le fichier)
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    implementation("androidx.core:core-ktx:1.13.1")
    // Base de données locale Room (au-dessus de SQLite)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    // Tests : calculs purs et dessin des écrans
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation(bom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
