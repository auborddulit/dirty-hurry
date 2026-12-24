// Dirty Hurry — itinéraires sans voiture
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
rootProject.name = "dirty-hurry"
include(":app")

// Kit graphisme commun aux apps d'auborddulit (sous-module Git, voir kit-graphisme-app/BRANCHER-LE-KIT.md).
include(":kit-base")
project(":kit-base").projectDir = file("kit-graphisme-app/kit-base")
include(":kit-compose")
project(":kit-compose").projectDir = file("kit-graphisme-app/kit-compose")
