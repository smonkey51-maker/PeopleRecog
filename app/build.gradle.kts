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

// Il modello dell'età sta in modelli/ perché è stato convertito; gli altri si scaricano a una revisione fissa e si controlla l'impronta.
abstract class ScaricaModelli : DefaultTask() {
    @get:Input abstract val modelli: MapProperty<String, String>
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
        }
    }
}

val scaricaModelli = tasks.register<ScaricaModelli>("scaricaModelli") {
    val hf = "https://huggingface.co"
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
        variante.sources.assets?.addStaticSourceDirectory(rootProject.file("modelli").path)
    }
}

dependencies {
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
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
