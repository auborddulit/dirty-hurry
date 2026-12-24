// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Numéro de version affiché dans « À propos » et dans chaque requête au serveur.
val versionAffichee = "0.1"

// Numéro de fabrication donné par GitHub Actions (1 ailleurs) : troisième chiffre de la version.
val numeroFabrication = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

// La clé de signature vit dans les secrets GitHub, jamais dans le dépôt.
// Sans ces variables, l'APK est signé avec la clé de test d'Android.
val cheminCle: String? = System.getenv("PADPERMI_KEYSTORE_FILE")?.takeIf { it.isNotBlank() }

android {
    namespace = "io.github.auborddulit.dirtyhurry"
    // Les bibliothèques demandent de compiler avec Android 37.1 ou plus ; l'app cible Android 16 (API 36).
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.auborddulit.dirtyhurry"
        minSdk = 26
        targetSdk = 36
        // Version commune à toutes les apps (guide du kit, § 13) : versionAffichee + numéro de fabrication.
        versionCode = numeroFabrication
        versionName = "$versionAffichee.$numeroFabrication"
        // Téléphones et tablettes ARM seulement : l'APK pèse deux fois moins lourd.
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    signingConfigs {
        if (cheminCle != null) {
            create("stable") {
                storeFile = file(cheminCle)
                storePassword = System.getenv("PADPERMI_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PADPERMI_KEY_ALIAS")
                keyPassword = System.getenv("PADPERMI_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (cheminCle != null) "stable" else "debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        localeFilters += listOf("en", "fr")
    }

    testOptions {
        unitTests {
            isReturnDefaultValues = true
            isIncludeAndroidResources = true
            all {
                // Les captures d'écran de l'essai de parcours sont écrites dans app/build/captures.
                it.systemProperty("roborazzi.test.record", "true")
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty(
                    "robolectric.dependency.repo.url",
                    "https://maven-central.storage-download.googleapis.com/maven2/",
                )
            }
        }
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
    }
}

// « Quoi de neuf » : CHANGELOG.md est copié dans l'app à chaque fabrication, pour y être lu tel quel.
abstract class CopierJournal : DefaultTask() {
    @get:InputFile
    abstract val journal: RegularFileProperty

    @get:OutputDirectory
    abstract val dossier: DirectoryProperty

    @TaskAction
    fun copier() {
        journal.get().asFile.copyTo(dossier.get().asFile.resolve("CHANGELOG.md"), overwrite = true)
    }
}

val copierJournal = tasks.register<CopierJournal>("copierJournal") {
    journal.set(rootProject.layout.projectDirectory.file("CHANGELOG.md"))
}

androidComponents {
    onVariants { variante ->
        variante.sources.assets?.addGeneratedSourceDirectory(copierJournal, CopierJournal::dossier)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.maplibre.gl:android-sdk:13.8.0")
    // Kit graphisme commun (thème, couleurs, composants des réglages), licence MIT.
    implementation(project(":kit-compose"))

    testImplementation("junit:junit:4.13.2")
    testImplementation("androidx.work:work-testing:2.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.11.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    // Essai de parcours de l'app sans téléphone (outils de test, non embarqués dans l'APK).
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core-ktx:1.7.0")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.82.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.82.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
