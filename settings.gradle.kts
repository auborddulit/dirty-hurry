// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Copie de Maven Central : le dépôt d'origine limite le téléchargement
        // des gros fichiers de Robolectric (erreur 429).
        maven("https://maven-central.storage-download.googleapis.com/maven2/") {
            content { includeGroupByRegex("org\\.robolectric.*") }
        }
        mavenCentral()
    }
}
rootProject.name = "padpermi"
include(":app")
