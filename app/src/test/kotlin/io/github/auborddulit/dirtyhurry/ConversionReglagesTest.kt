// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.auborddulit.kit.Accent
import io.github.auborddulit.kit.ModeTheme
import io.github.auborddulit.dirtyhurry.data.LanguageChoice
import io.github.auborddulit.dirtyhurry.data.Settings
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.TransferComfort
import io.github.auborddulit.dirtyhurry.model.TripPreference
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Passage au kit graphisme (ticket n° 55) : les réglages enregistrés par les versions d'avant,
 * écrits ici tels quels (texte brut), sont convertis sans rien perdre. Données fictives.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = AppDEssai::class)
class ConversionReglagesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("dirtyhurry", Context.MODE_PRIVATE)

    // Le reste des données, au format des versions d'avant le kit.
    private val ancienDepart = """{"name":"Gare Sud de France","id":"gare_sdf","lat":43.5948,"lon":3.9234}"""
    private val ancienneArrivee = """{"name":"Le Vigan","id":"le_vigan","lat":43.9906,"lon":3.6063,"area":"Gard"}"""
    private val anciennesDonnees = mapOf(
        "favorite_trips" to """[{"from":$ancienDepart,"to":$ancienneArrivee,"modes":["COACH","TRAM"],"usualDepartureMinutes":450}]""",
        "favorite_stops" to """[{"name":"Ganges - Mairie","id":"ganges_mairie","lat":43.9339,"lon":3.7086}]""",
        "hidden_lines" to """{"ganges_mairie":[{"line":{"kind":"COACH","label":"608","network":"liO"},"destination":"Montpellier"}]}""",
        "recents" to """[{"from":$ancienneArrivee,"to":$ancienDepart}]""",
        "saved_places" to """[{"name":"Maison","place":{"name":"1 rue des Essais","lat":43.6,"lon":3.88,"isStop":false}}]""",
    )

    @Before
    fun setUp() {
        prefs.edit().clear().commit()
    }

    /** Un bloc de réglages tel que l'ancienne version l'écrivait (valeurs par défaut omises). */
    private fun ancienBloc(accent: String?, theme: String?): String {
        val champs = listOfNotNull(
            accent?.let { "\"accent\":\"$it\"" },
            theme?.let { "\"theme\":\"$it\"" },
            "\"language\":\"FRENCH\"",
            "\"notifications\":true",
            "\"locationAsked\":true",
            "\"modes\":[\"REGIONAL\",\"COACH\",\"BIKE\"]",
            "\"preference\":\"LEAST_WALKING\"",
        )
        return champs.joinToString(",", "{", "}")
    }

    private fun ouvrir(accent: String?, theme: String?): Store {
        val edit = prefs.edit().putString("settings", ancienBloc(accent, theme))
        anciennesDonnees.forEach { (cle, valeur) -> edit.putString(cle, valeur) }
        edit.commit()
        return Store(context)
    }

    private fun verifierRienPerdu(store: Store) {
        val s = store.settings.value
        assertEquals(LanguageChoice.FRENCH, s.language)
        assertTrue(s.notifications)
        assertTrue(s.locationAsked)
        assertEquals(setOf(ModeFilter.REGIONAL, ModeFilter.COACH, ModeFilter.BIKE), s.modes)
        assertEquals(TripPreference.LEAST_WALKING, s.preference)
        // Réglage arrivé après : absent de l'ancien texte, il prend sa valeur par défaut.
        assertEquals(TransferComfort.NORMAL, s.transferComfort)
        assertEquals(LanguageChoice.FRENCH, Store.languageOf(context))

        // Les trajets favoris d'avant le ticket n° 46 (une recherche et une heure habituelle) sont supprimés,
        // sans rien emporter d'autre : voir TrajetsFavorisTest.
        assertTrue(store.favoriteTrips.value.isEmpty())
        assertEquals("Ganges - Mairie", store.favoriteStops.value.single().name)
        val cachee = store.hiddenLines.value.getValue("ganges_mairie").single()
        assertEquals(VehicleKind.COACH, cachee.line.kind)
        assertEquals("608", cachee.line.label)
        assertEquals("Montpellier", cachee.destination)
        assertEquals("Le Vigan", store.recents.value.single().from.name)
        val lieu = store.savedPlaces.value.single()
        assertEquals("Maison", lieu.name)
        assertFalse(lieu.place.isStop)
    }

    @Test
    fun `chacun des six anciens accents est converti, sans rien perdre`() {
        val attendus = mapOf(
            // Genêt (Ocre avant) est la valeur par défaut : l'ancienne version ne l'écrivait pas. On essaie les deux.
            null to Accent.GENET,
            "OCRE" to Accent.GENET,
            "PRUNE" to Accent.GRENAT,
            "SAUGE" to Accent.SYSTEME,
            "TERRACOTTA" to Accent.SYSTEME,
            "ARDOISE" to Accent.SYSTEME,
            "ARGILE" to Accent.SYSTEME,
        )
        attendus.forEach { (ancien, nouveau) ->
            setUp()
            val store = ouvrir(accent = ancien, theme = "DARK")
            assertEquals("accent $ancien", nouveau, store.settings.value.accent)
            assertEquals(ModeTheme.SOMBRE, store.settings.value.theme)
            verifierRienPerdu(store)
        }
    }

    @Test
    fun `chaque accent de l'ancienne palette du kit est converti, sans rien perdre`() {
        val attendus = mapOf(
            "sarcelle" to Accent.TORRENT,
            "bleu" to Accent.GENTIANE,
            "prune" to Accent.GRENAT,
            "cuivre" to Accent.ABRICOT,
            "ocre" to Accent.GENET,
            "vert" to Accent.SAPIN,
        )
        attendus.forEach { (ancien, nouveau) ->
            setUp()
            val store = ouvrir(accent = ancien, theme = "sombre")
            assertEquals("accent $ancien", nouveau, store.settings.value.accent)
            assertEquals(ModeTheme.SOMBRE, store.settings.value.theme)
            verifierRienPerdu(store)
        }
    }

    @Test
    fun `chacun des trois anciens themes est converti, sans rien perdre`() {
        val attendus = mapOf(
            // « Système » était la valeur par défaut : l'ancienne version ne l'écrivait pas.
            null to ModeTheme.SYSTEME,
            "SYSTEM" to ModeTheme.SYSTEME,
            "LIGHT" to ModeTheme.CLAIR,
            "DARK" to ModeTheme.SOMBRE,
        )
        attendus.forEach { (ancien, nouveau) ->
            setUp()
            val store = ouvrir(accent = "SAUGE", theme = ancien)
            assertEquals("thème $ancien", nouveau, store.settings.value.theme)
            assertEquals(Accent.SYSTEME, store.settings.value.accent)
            verifierRienPerdu(store)
        }
    }

    @Test
    fun `les reglages convertis sont reecrits avec les cles du kit, puis relus a l'identique`() {
        ouvrir(accent = "TERRACOTTA", theme = "LIGHT")
        val reecrit = prefs.getString("settings", null)!!
        assertTrue(reecrit, "\"accent\":\"systeme\"" in reecrit)
        assertTrue(reecrit, "\"theme\":\"clair\"" in reecrit)
        assertFalse(reecrit, "TERRACOTTA" in reecrit || "LIGHT" in reecrit)

        val relu = Store(context)
        assertEquals(Accent.SYSTEME, relu.settings.value.accent)
        assertEquals(ModeTheme.CLAIR, relu.settings.value.theme)
        verifierRienPerdu(relu)
    }

    @Test
    fun `un nouveau choix est enregistre et relu`() {
        Store(context).updateSettings { it.copy(accent = Accent.ABRICOT, theme = ModeTheme.SOMBRE) }
        val relu = Store(context).settings.value
        assertEquals(Accent.ABRICOT, relu.accent)
        assertEquals(ModeTheme.SOMBRE, relu.theme)
    }

    @Test
    fun `une nouvelle installation part sur Genet et le theme du telephone`() {
        val s = Store(context).settings.value
        assertEquals(Settings(), s)
        assertEquals(Accent.GENET, s.accent)
        assertEquals(ModeTheme.SYSTEME, s.theme)
    }

    @Test
    fun `une valeur inconnue donne Systeme sans effacer le reste`() {
        val store = ouvrir(accent = "FRAMBOISE", theme = "CREPUSCULE")
        assertEquals(Accent.SYSTEME, store.settings.value.accent)
        assertEquals(ModeTheme.SYSTEME, store.settings.value.theme)
        verifierRienPerdu(store)
    }
}
