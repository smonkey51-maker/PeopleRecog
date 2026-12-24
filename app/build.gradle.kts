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
        "eta.onnx",
        "$hf/public-data/insightface/resolve/33c1063c49c785b7652d3fd529f86fa4f149392b/models/buffalo_l/genderage.onnx " +
            "4fde69b1c810857b88c64a335084f1c3fe8f01246c9a191b48c7bb756d6652fb",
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
