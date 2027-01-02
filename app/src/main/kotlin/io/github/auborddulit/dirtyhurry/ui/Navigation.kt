// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.DirtyHurryApp
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.location.Locator
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.model.SearchLinks
import io.github.auborddulit.dirtyhurry.ui.arret.ArretScreen
import io.github.auborddulit.dirtyhurry.ui.arret.StopViewModel
import io.github.auborddulit.dirtyhurry.ui.cartearrets.CarteArretsScreen
import io.github.auborddulit.dirtyhurry.ui.cartetrajet.CarteTrajetScreen
import io.github.auborddulit.dirtyhurry.ui.components.AppIcons
import io.github.auborddulit.dirtyhurry.ui.departs.DepartsScreen
import io.github.auborddulit.dirtyhurry.ui.departs.NearbyViewModel
import io.github.auborddulit.dirtyhurry.ui.detail.DetailScreen
import io.github.auborddulit.dirtyhurry.ui.favoris.FavorisScreen
import io.github.auborddulit.dirtyhurry.ui.favoris.HomeViewModel
import io.github.auborddulit.dirtyhurry.ui.itineraire.GeneralOptionsScreen
import io.github.auborddulit.dirtyhurry.ui.itineraire.ItineraireScreen
import io.github.auborddulit.dirtyhurry.ui.itineraire.OptionsScreen
import io.github.auborddulit.dirtyhurry.ui.itineraire.TripSearchViewModel
import io.github.auborddulit.dirtyhurry.ui.reglages.AProposScreen
import io.github.auborddulit.dirtyhurry.ui.reglages.NouveautesScreen
import io.github.auborddulit.dirtyhurry.ui.reglages.ReglagesScreen
import io.github.auborddulit.dirtyhurry.ui.trajets.TrajetsScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Les écrans de l'app. */
object Routes {
    const val FAVORIS = "favoris"
    const val ITINERAIRE = "itineraire"
    const val TRAJETS = "trajets"
    const val DETAIL = "detail"
    const val CARTE_TRAJET = "carte-trajet"
    const val DEPARTS = "departs"
    const val ARRET = "arret?id={id}&name={name}&lat={lat}&lon={lon}"
    const val CARTE_ARRETS = "carte-arrets"
    const val REGLAGES = "reglages"
    const val OPTIONS = "options"
    const val OPTIONS_GENERALES = "options-generales"
    const val APROPOS = "apropos"
    const val NOUVEAUTES = "nouveautes"

    fun arret(stop: Place): String =
        "arret?id=${Uri.encode(stop.id.orEmpty())}&name=${Uri.encode(stop.name)}&lat=${stop.lat}&lon=${stop.lon}"
}

private enum class Tab(val route: String, val label: Int, val icon: ImageVector, val routes: Set<String>) {
    FAVORIS(Routes.FAVORIS, R.string.tab_favorites, AppIcons.Star, setOf(Routes.FAVORIS)),
    ITINERAIRE(Routes.ITINERAIRE, R.string.tab_itinerary, AppIcons.Route, setOf(Routes.ITINERAIRE, Routes.TRAJETS, Routes.DETAIL)),
    DEPARTS(Routes.DEPARTS, R.string.tab_departures, AppIcons.Clock, setOf(Routes.DEPARTS, Routes.ARRET)),
}

@Composable
fun DirtyHurryRoot(app: DirtyHurryApp, link: String? = null, onLinkHandled: () -> Unit = {}) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tab = Tab.entries.firstOrNull { route in it.routes }
    val c = Kit.couleurs

    // Ces trois états sont partagés entre plusieurs écrans : ils vivent aussi longtemps que l'activité.
    val home: HomeViewModel = viewModel { HomeViewModel(app.store, app.motis) }
    val search: TripSearchViewModel = viewModel {
        TripSearchViewModel(app.store, app.motis, locate = { Locator.current(app, Locator.LIVE_NANOS) })
    }
    val nearby: NearbyViewModel = viewModel { NearbyViewModel(app.store, app.motis) }

    val undoLabel = stringResource(R.string.action_cancel)
    val positionName = stringResource(R.string.place_my_position)
    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    // Revenir au formulaire depuis un autre onglet commence une recherche : ses options repartent des réglages
    // généraux. Sans quitter l'onglet (trajets, détail), c'est la même recherche, et elle garde les siennes.
    val openItinerary: () -> Unit = {
        if (tab != Tab.ITINERAIRE) search.resetOptions()
        nav.openTab(Routes.ITINERAIRE)
    }

    // Lien reçu d'une autre application : lisible, il ouvre la recherche déjà remplie ; sinon, l'accueil.
    LaunchedEffect(link) {
        if (link == null) return@LaunchedEffect
        // À l'ouverture de l'app, les écrans ne sont pas encore en place : on attend le premier.
        nav.currentBackStackEntryFlow.first()
        val wanted = SearchLinks.parse(link)
        if (wanted != null) {
            search.openLink(wanted)
            nav.openTab(Routes.ITINERAIRE)
        } else {
            nav.openTab(Routes.FAVORIS)
        }
        onLinkHandled()
    }

    Scaffold(
        containerColor = c.fond,
        contentColor = c.texte,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (tab != null) {
                NavigationBar(containerColor = c.carte, tonalElevation = 0.dp) {
                    Tab.entries.forEach { item ->
                        val selected = item == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { if (item == Tab.ITINERAIRE) openItinerary() else nav.openTab(item.route) },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = {
                                Text(
                                    stringResource(item.label),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = c.accentDoux,
                                selectedIconColor = c.texte,
                                selectedTextColor = c.texte,
                                unselectedIconColor = c.texte,
                                unselectedTextColor = c.texteSecondaire,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            NavHost(nav, startDestination = Routes.FAVORIS) {
                composable(Routes.FAVORIS) {
                    FavorisScreen(
                        viewModel = home,
                        onOpenTrip = { trip ->
                            // Le trajet enregistré s'ouvre tel quel, même sans connexion.
                            search.openSavedTrip(trip)
                            nav.navigate(Routes.DETAIL)
                        },
                        onSearchAgain = { trip ->
                            search.searchAgain(trip)
                            nav.navigate(Routes.TRAJETS)
                        },
                        onOpenStop = { nav.navigate(Routes.arret(it)) },
                        onOpenPlace = { saved ->
                            // Position déjà autorisée : on part de là où l'on est. Sinon, il reste à choisir le départ.
                            if (search.openPlace(saved, positionName.takeIf { Locator.hasPermission(app) })) {
                                nav.navigate(Routes.TRAJETS)
                            } else {
                                nav.openTab(Routes.ITINERAIRE)
                            }
                        },
                        onNewItinerary = openItinerary,
                        onFindStop = { nav.openTab(Routes.DEPARTS) },
                        onSettings = { nav.navigate(Routes.REGLAGES) },
                        onMessage = showMessage,
                        onRemoved = { message, undo ->
                            scope.launch {
                                snackbar.currentSnackbarData?.dismiss()
                                val result = snackbar.showSnackbar(
                                    message, actionLabel = undoLabel, duration = SnackbarDuration.Long,
                                )
                                if (result == SnackbarResult.ActionPerformed) undo()
                            }
                        },
                    )
                }
                composable(Routes.ITINERAIRE) {
                    ItineraireScreen(search, onOptions = { nav.navigate(Routes.OPTIONS) }, onSearch = { nav.navigate(Routes.TRAJETS) }, onMessage = showMessage)
                }
                composable(Routes.TRAJETS) {
                    TrajetsScreen(
                        search,
                        onBack = { nav.popBackStack() },
                        onOpen = { nav.navigate(Routes.DETAIL) },
                        onEdit = {
                            // Venu du formulaire, on y retourne ; venu d'un favori, on l'ouvre à la place de la liste.
                            if (!nav.popBackStack(Routes.ITINERAIRE, inclusive = false)) nav.openTab(Routes.ITINERAIRE)
                        },
                    )
                }
                composable(Routes.DETAIL) {
                    DetailScreen(
                        search,
                        onBack = { nav.popBackStack() },
                        onMap = { nav.navigate(Routes.CARTE_TRAJET) },
                        onMessage = showMessage,
                        onSearchAgain = {
                            // Détail ouvert depuis un favori : la liste des trajets n'est pas derrière, on l'ouvre à sa place.
                            if (!nav.popBackStack(Routes.TRAJETS, inclusive = false)) {
                                nav.navigate(Routes.TRAJETS) { popUpTo(Routes.DETAIL) { inclusive = true } }
                            }
                        },
                    )
                }
                composable(Routes.CARTE_TRAJET) {
                    CarteTrajetScreen(search, onBack = { nav.popBackStack() })
                }
                composable(Routes.DEPARTS) {
                    DepartsScreen(
                        nearby,
                        onOpenStop = { nav.navigate(Routes.arret(it)) },
                        onMap = { nav.navigate(Routes.CARTE_ARRETS) },
                    )
                }
                composable(
                    Routes.ARRET,
                    arguments = listOf(
                        navArgument("id") { type = NavType.StringType; defaultValue = "" },
                        navArgument("name") { type = NavType.StringType; defaultValue = "" },
                        navArgument("lat") { type = NavType.StringType; defaultValue = "0" },
                        navArgument("lon") { type = NavType.StringType; defaultValue = "0" },
                    ),
                ) { stopEntry ->
                    val args = stopEntry.arguments
                    val stop = Place(
                        name = args?.getString("name").orEmpty(),
                        id = args?.getString("id").orEmpty(),
                        lat = args?.getString("lat")?.toDoubleOrNull() ?: 0.0,
                        lon = args?.getString("lon")?.toDoubleOrNull() ?: 0.0,
                    )
                    val stopViewModel: StopViewModel = viewModel { StopViewModel(stop, app.store, app.motis) }
                    ArretScreen(stopViewModel, onBack = { nav.popBackStack() }, onMessage = showMessage)
                }
                composable(Routes.CARTE_ARRETS) {
                    CarteArretsScreen(nearby, onBack = { nav.popBackStack() }, onOpenStop = { nav.navigate(Routes.arret(it)) })
                }
                composable(Routes.OPTIONS) {
                    OptionsScreen(search, onBack = { nav.popBackStack() })
                }
                composable(Routes.OPTIONS_GENERALES) {
                    GeneralOptionsScreen(app.store, onBack = { nav.popBackStack() })
                }
                composable(Routes.REGLAGES) {
                    ReglagesScreen(
                        app.store,
                        onBack = { nav.popBackStack() },
                        onMessage = showMessage,
                        onTripOptions = { nav.navigate(Routes.OPTIONS_GENERALES) },
                        onAbout = { nav.navigate(Routes.APROPOS) },
                    )
                }
                composable(Routes.APROPOS) {
                    AProposScreen(
                        onBack = { nav.popBackStack() },
                        onChangelog = { nav.navigate(Routes.NOUVEAUTES) },
                    )
                }
                composable(Routes.NOUVEAUTES) {
                    NouveautesScreen(onBack = { nav.popBackStack() })
                }
            }
        }
    }
}

/** Ouvre un onglet en revenant à sa racine, sans empiler les écrans. */
private fun NavHostController.openTab(route: String) {
    if (route == Routes.FAVORIS) {
        popBackStack(Routes.FAVORIS, inclusive = false)
    } else {
        navigate(route) {
            popUpTo(Routes.FAVORIS) { inclusive = false }
            launchSingleTop = true
        }
    }
}
