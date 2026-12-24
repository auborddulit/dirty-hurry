// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.data.favoriteTripKey
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.StatusKind
import io.github.auborddulit.dirtyhurry.model.VehicleKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Les trajets favoris sont enregistrés en entier sur le téléphone (`Itinerary`, `Leg`, `StopPass`, `GeoPoint`).
 * Le fichier `enregistrement/saved_trips_2026-12.json` est le texte brut écrit par la version du ticket n° 46,
 * figé tel quel (seuls les tracés ont été raccourcis à leurs deux bouts). Données fictives.
 *
 * Si cet essai échoue, une version de l'app ne sait plus relire les trajets favoris déjà enregistrés : ils
 * s'effaceraient tous sans message chez les utilisateurs. Ne pas modifier le fichier pour le faire passer :
 * donner une valeur par défaut au nouveau champ, ou convertir l'ancien à la lecture.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = AppDEssai::class)
class RelectureTrajetsFavorisTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("dirtyhurry", Context.MODE_PRIVATE)

    /** Lundi 14 décembre 2026, 10:20 à Paris : avant les deux trajets, qui ne sont donc pas effacés. */
    private val now = 1_797_240_000L

    private val brut: String = javaClass.getResource("/enregistrement/saved_trips_2026-12.json")!!.readText()

    @Before
    fun setUp() {
        prefs.edit().clear().putString("saved_trips", brut).commit()
    }

    @Test
    fun `les trajets favoris enregistres par la version du ticket 46 se relisent sans rien perdre`() {
        val trips = Store(context) { now }.favoriteTrips.value
        assertEquals(2, trips.size)

        // Premier trajet : Gare Sud de France → Le Vigan, tram 1 puis car 608, valeurs par défaut omises du texte.
        val vigan = trips[0]
        assertEquals("Gare Sud de France", vigan.from.name)
        assertEquals("fr-offre-de-transport-tam-en-temps-reel-gtfs-rt-urbain-et-suburbain_U_41269", vigan.from.id)
        assertEquals("Le Vigan", vigan.to.name)
        assertEquals("Gard", vigan.to.area)
        assertNull(vigan.via)
        assertEquals(ModeFilter.ALL_TRANSIT, vigan.modes)
        assertFalse(vigan.longWalk)
        assertFalse(vigan.gone)
        assertTrue(vigan.communes.isEmpty())
        assertEquals(1_797_000_000L, vigan.updatedAt)

        val it = vigan.itinerary
        assertEquals(1_797_245_460L, it.start)
        assertEquals(1_797_253_500L, it.end)
        assertEquals(1, it.transfers)
        assertEquals(
            listOf(VehicleKind.WALK, VehicleKind.TRAM, VehicleKind.WALK, VehicleKind.COACH, VehicleKind.WALK),
            it.legs.map { leg -> leg.kind },
        )
        val tram = it.legs[1]
        assertEquals("1", tram.line?.label)
        assertEquals("TaM", tram.line?.network)
        assertEquals("Mosson", tram.headsign)
        assertEquals("Gare Sud de France", tram.fromName)
        assertEquals("Occitanie Hôpitaux - Facultés", tram.toName)
        assertEquals(1_797_245_760L, tram.scheduledStart)
        assertEquals("20261214_11:56_fr-offre-de-transport-tam-en-temps-reel-gtfs-rt-urbain-et-suburbain_U_1583583665-14", tram.tripId)
        assertEquals("fr-offre-de-transport-tam-en-temps-reel-gtfs-rt-urbain-et-suburbain_41269", tram.fromStopId)
        assertEquals(StatusKind.THEORETICAL, tram.status?.kind)
        assertEquals("Odysseum", tram.intermediateStops.first().name)
        assertEquals(43.6038, tram.intermediateStops.first().point!!.lat, 1e-9)
        assertEquals(2, tram.path.size)
        assertEquals(43.597053, tram.path.first().lat, 1e-9)
        val car = it.legs[3]
        assertEquals("608", car.line?.label)
        assertEquals("20261214_12:45_fr-reseau-lio-occitanie_1005369-1012084", car.tripId)

        // Second trajet : depuis « Ma position », sans les coordonnées, plus proposé, avec la longue marche.
        val position = trips[1]
        assertTrue(position.from.here)
        assertEquals(0.0, position.from.lat, 0.0)
        assertEquals(0.0, position.from.lon, 0.0)
        assertTrue(position.gone)
        assertTrue(position.longWalk)
        assertEquals("Montpellier Sud de France", position.fromName)
        assertEquals(VehicleKind.TRAIN, position.itinerary.legs.first().kind)
        assertEquals("OUIGO", position.itinerary.legs.first().line?.label)

        // Les clés restent les mêmes : l'étoile du détail reconnaît encore ces trajets.
        trips.forEach { trip -> assertEquals(favoriteTripKey(trip.from, trip.to, trip.via, trip.itinerary), trip.key) }
        assertEquals(2, trips.map { trip -> trip.key }.distinct().size)
    }

    @Test
    fun `les trajets relus sont reecrits a l'identique et se relisent encore`() {
        val store = Store(context) { now }
        val first = store.favoriteTrips.value
        // Une écriture (ici : marquer le premier comme mis à jour) réécrit toute la liste au format du jour.
        store.updateFavoriteTrip(first[0].key) { trip -> trip.copy(updatedAt = now) }
        val again = Store(context) { now }.favoriteTrips.value
        assertEquals(2, again.size)
        assertEquals(now, again[0].updatedAt)
        assertEquals(first[0].itinerary, again[0].itinerary)
        assertEquals(first[1], again[1])
    }
}
