import java.io.File
import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val numeroBuild = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "it.nforcolin.peoplerecog"
    compileSdk { version = release(37) { minorApiLevel = 1 } }

    defaultConfig {
        applicationId = "it.nforcolin.peoplerecog"
        minSdk = 29
        targetSdk = 37
        versionCode = numeroBuild
        versionName = "1.0.$numeroBuild"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Chiave fissa e non segreta: ogni build ha la stessa firma e si installa sopra la precedente.
    signingConfigs {
        create("fissa") {
            storeFile = file("prova.keystore")
            storePassword = "peoplerecog"
            keyAlias = "prova"
            keyPassword = "peoplerecog"
        }
    }
    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("fissa")
            ndk { abiFilters += listOf("arm64-v8a", "x86_64") } // x86_64 serve all'emulatore
        }
        release {
            signingConfig = signingConfigs.getByName("fissa")
            ndk { abiFilters += "arm64-v8a" }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { compose = true }
    androidResources { noCompress += "onnx" }
    lint {
        abortOnError = true
        checkReleaseBuilds = false
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

// I modelli non stanno nel repo: si scaricano a una revisione fissa e si controlla l'impronta.
abstract class ScaricaModelli : DefaultTask() {
    @get:Input abstract val modelli: MapProperty<String, String>
    @get:InputFile abstract val riduttore: RegularFileProperty
    @get:OutputDirectory abstract val cartella: DirectoryProperty

    @TaskAction
    fun scarica() {
        modelli.get().forEach { (nome, origine) ->
            val (indirizzo, impronta) = origine.split(" ")
            val file = cartella.file(nome).get().asFile
            file.parentFile.mkdirs()
            URI(indirizzo).toURL().openStream().use { dati -> file.outputStream().use { dati.copyTo(it) } }
            val calcolata = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
                .joinToString("") { "%02x".format(it) }
            check(calcolata == impronta) { "Impronta errata per $nome: $calcolata" }
            if (nome == "eta.onnx") riduci(file)
        }
    }

    /** Serve python3 con i pacchetti onnx e onnxruntime. */
    private fun riduci(file: File) {
        val intero = File(temporaryDir, file.name)
        file.copyTo(intero, overwrite = true)
        val esito = ProcessBuilder("python3", riduttore.get().asFile.path, intero.path, file.path)
            .inheritIO().start().waitFor()
        check(esito == 0) { "Riduzione di ${file.name} fallita" }
        intero.delete()
    }
}

val scaricaModelli = tasks.register<ScaricaModelli>("scaricaModelli") {
    val hf = "https://huggingface.co"
    riduttore.set(rootProject.file("strumenti/riduci_eta.py"))
    modelli.put(
        "volto.onnx",
        "$hf/opencv/face_recognition_sface/resolve/3d7082438a6e4551e840c9b2bb60b71e8da4b524/face_recognition_sface_2021dec.onnx " +
            "0ba9fbfa01b5270c96627c4ef784da859931e02f04419c829e83484087c34e79",
    )
    modelli.put(
        "umore.onnx",
        "$hf/opencv/facial_expression_recognition/resolve/b473270576eabddaacffd08adb4bed27b3fc54e6/" +
            "facial_expression_recognition_mobilefacenet_2022july.onnx " +
            "4f61307602fc089ce20488a31d4e4614e3c9753a7d6c41578c854858b183e1a9",
    )
    modelli.put(
        "eta.onnx",
        "$hf/onnx-community/age-gender-prediction-ONNX/resolve/6c138f6454d37dd55e5d4648e23e1ec23844e705/onnx/model.onnx " +
            "0c35c868ea8ffba6d5fe727c1a6b82d9da600e690342d58ca268270560e28304",
    )
    modelli.put(
        "eta_fasce.onnx",
        "$hf/onnx-community/fairface_age_image_detection-ONNX/resolve/fd04cddf04982f6acc1ac76fb1a31b44c9285596/onnx/model_quantized.onnx " +
            "42633bffee3cb91118f90cc97311270a4f94fa9f8eb7023e277ce045b2b91223",
    )
    modelli.put(
        "umore2.onnx",
        "$hf/GlucoseDao/face-expression-emotiefflib/resolve/c3fab53fdaa083258050431b00507d651c447658/face_expression.onnx " +
            "ffc8192eeb97fdd8137175c165abd237dff165dd0e6250ae5f7c80e3fe228bc0",
    )
    modelli.put(
        "umore3.onnx",
        "$hf/Xenova/facial_emotions_image_detection/resolve/e039a363ab5d9e1b82eb08b3af90b4648cb8f696/onnx/model_quantized.onnx " +
            "539b7b281d5fa35315c0cd0e54f2d1d5434c9bddfcf824488f355ae1dd1921c3",
    )
}

androidComponents {
    onVariants { variante ->
        variante.sources.assets?.addGeneratedSourceDirectory(scaricaModelli, ScaricaModelli::cartella)
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.camera:camera-camera2:1.7.0")
    implementation("androidx.camera:camera-lifecycle:1.7.0")
    implementation("androidx.camera:camera-view:1.7.0")

    implementation("com.google.mlkit:face-detection:16.1.7")
    implementation("com.google.mlkit:pose-detection:18.0.0-beta5")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")

    testImplementation("junit:junit:4.13.2")

    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
}
