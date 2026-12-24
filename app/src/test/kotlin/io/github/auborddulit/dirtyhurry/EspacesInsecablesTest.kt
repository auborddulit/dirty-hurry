// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later
package io.github.auborddulit.dirtyhurry

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Typographie des textes français : devant « min », « h », « : », « ; », « ? », « ! » et dans les guillemets « »,
 * l'espace est insécable (écrite `\u00A0`), pour ne jamais couper « +4 / min » en deux lignes.
 */
class EspacesInsecablesTest {
    /** Une espace ordinaire (tapée ou écrite `\u0020`) à un endroit où elle doit être insécable. */
    private val espaceOrdinaire = Regex("""(\s|\\u0020)((min|h)\b|[:;?!»])|«(\s|\\u0020)""")

    private fun faute(texte: String): String? = espaceOrdinaire.find(texte)?.value

    @Test
    fun `les textes francais ont leurs espaces insecables`() {
        val file = File("src/main/res/values-fr/strings.xml")
        assertTrue("introuvable : ${file.absolutePath}", file.exists())
        // Les commentaires et les noms de ressources ne comptent pas, seulement le texte des « string » et des « item ».
        val textes = Regex("""<(string|item)\b([^>]*)>(.*?)</\1>""", RegexOption.DOT_MATCHES_ALL).findAll(file.readText()).toList()
        assertTrue("trop peu de textes lus : ${textes.size}", textes.size > 300)
        val fautes = textes.mapNotNull { texte ->
            faute(texte.groupValues[3])?.let { "« $it » dans${texte.groupValues[2]} : ${texte.groupValues[3]}" }
        }
        assertTrue("Espace ordinaire au lieu d'une espace insécable (\\u00A0) :\n" + fautes.joinToString("\n"), fautes.isEmpty())
    }

    @Test
    fun `la relecture voit les fautes et accepte les bonnes formes`() {
        listOf("+%1\$d min", "1 h 15", "Durée : %1\$s", "Où vas-tu ?", "Voilà !", "« Ajouter\\u00A0»", "«\\u00A0Ajouter »", "Durée\\u0020: 4")
            .forEach { assertTrue(it, faute(it) != null) }
        listOf("+%1\$d\\u00A0min", "1\\u00A0h\\u00A015", "Durée\\u00A0: %1\$s", "«\\u00A0Ajouter\\u00A0»", "«\u00A0Ajouter\u00A0»", "15 minutes", "à 12:10", "toutes les heures")
            .forEach { assertEquals(it, null, faute(it)) }
    }
}
