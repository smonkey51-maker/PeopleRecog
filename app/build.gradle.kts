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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("prova") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            ndk { abiFilters.clear(); abiFilters += "x86_64" }
            proguardFiles("proguard-prova.pro")
            testProguardFiles("proguard-apk-prove.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { compose = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
    // Librerie native compresse: l'APK si scarica in metà tempo, e si riscarica a ogni aggiornamento.
    packaging { jniLibs { useLegacyPackaging = true } }
    // Le prove girano sul codice ridotto da R8, come quello pubblicato.
    testBuildType = "prova"
    lint {
        abortOnError = true
        checkReleaseBuilds = false
        disable += listOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
}

// Le foto delle schermate si fanno solo su richiesta: -Pfoto=cartella
tasks.withType<Test>().configureEach { providers.gradleProperty("foto").orNull?.let { systemProperty("foto", it) } }

dependencies {
    implementation("androidx.activity:activity-compose:1.13.1")
    // Una delle librerie porta WorkManager 2.7, che col codice ridotto fa chiudere l'app all'avvio: serve una versione recente.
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
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    "provaImplementation"(platform("androidx.compose:compose-bom:2026.12.00"))
    "provaImplementation"("androidx.compose.ui:ui-test-manifest")

    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
}
