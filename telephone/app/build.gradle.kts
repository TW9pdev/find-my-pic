import java.util.Properties

plugins { id("com.android.application") }

// Signing: local files, never shared. -Pessai adds the emulator ABI.
fun lire(nom: String) = Properties().apply { val f = rootProject.file(nom); if (f.exists()) f.inputStream().use { load(it) } }
fun choix(nom: String) = providers.gradleProperty(nom).orNull
// The author's private edition, not in the repository: without this folder, only the public "github" edition exists.
val maison = rootProject.file("../maison").takeIf { it.isDirectory }
val signature = lire("signature.properties")

android {
    namespace = "fr.tw9p.findmeme"
    compileSdk { version = release(37) { minorApiLevel = 2 } }
    defaultConfig {
        applicationId = "fr.tw9p.findmeme"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        ndk { abiFilters += "arm64-v8a"; if (choix("essai") != null) abiFilters += "x86_64" }
    }
    buildFeatures { buildConfig = true }
    flavorDimensions += "edition"
    productFlavors {
        create("github") { applicationId = "fr.tw9p.findmeme.app" }
        if (maison != null) for (n in listOf("complet", "leger")) create(n) {
            // It has its own version numbers.
            val v0 = lire("../maison/version.properties"); versionCode = choix("vc")?.toInt() ?: v0.getProperty("code").toInt(); versionName = choix("vc")?.let { "0.$it.0" } ?: v0.getProperty("nom")
            for ((c, v) in lire(choix("reglages") ?: "../maison/pi.properties")) buildConfigField("String", c.toString().uppercase(), "\"$v\"")
        }
    }
    sourceSets {
        getByName("github").assets.srcDir("modele")
        if (maison != null) { getByName("complet").assets.srcDir("modele"); for (n in listOf("complet", "leger")) getByName(n) { java.srcDir(maison.resolve("java")); manifest.srcFile(maison.resolve("AndroidManifest.xml")) } }
    }
    // Encrypted block meant for Google Play only: not needed here.
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    androidResources { noCompress += listOf("onnx", "bin") }
    signingConfigs {
        if (signature.containsKey("fichier")) create("release") {
            storeFile = rootProject.file(signature.getProperty("fichier")); storePassword = signature.getProperty("motDePasse")
            keyAlias = signature.getProperty("alias"); keyPassword = signature.getProperty("motDePasse")
        }
    }
    buildTypes { release { isMinifyEnabled = true; isShrinkResources = true; proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "garder.pro"); signingConfig = signingConfigs.findByName("release") } }
    lint { checkReleaseBuilds = false }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
dependencies {
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
}
