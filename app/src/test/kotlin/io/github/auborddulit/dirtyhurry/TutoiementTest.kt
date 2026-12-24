// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.auborddulit.dirtyhurry

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les textes français tutoient (kit graphisme, § 9) : aucun « vous », « votre » ou « vos ». */
class TutoiementTest {
    @Test
    fun `les textes francais ne vouvoient pas`() {
        val file = File("src/main/res/values-fr/strings.xml")
        assertTrue("introuvable : ${file.absolutePath}", file.exists())
        val vouvoiement = Regex("(?<!rendez-)\\b(vous|votre|vos)\\b", RegexOption.IGNORE_CASE) // « rendez-vous » est un nom
        val fautes = file.readLines().mapIndexedNotNull { i, ligne ->
            // Les noms de ressources et les balises ne comptent pas, seulement le texte.
            val texte = ligne.substringAfter('>', "").substringBeforeLast('<', "")
            vouvoiement.find(texte)?.let { "ligne ${i + 1} : « ${it.value} » dans $ligne" }
        }
        assertTrue("Vouvoiement trouvé :\n" + fautes.joinToString("\n"), fautes.isEmpty())
    }
}
