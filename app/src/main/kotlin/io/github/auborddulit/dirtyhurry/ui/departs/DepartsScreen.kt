// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.departs

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.model.NearbyStop
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.ui.components.EmptyState
import io.github.auborddulit.dirtyhurry.ui.components.ErrorState
import io.github.auborddulit.dirtyhurry.ui.components.LineBadge
import io.github.auborddulit.dirtyhurry.ui.components.LoadingBanner
import io.github.auborddulit.dirtyhurry.ui.components.AppIcons
import io.github.auborddulit.dirtyhurry.ui.components.PlaceRow
import io.github.auborddulit.dirtyhurry.ui.components.SecondaryButton
import io.github.auborddulit.dirtyhurry.ui.components.SectionTitle
import io.github.auborddulit.dirtyhurry.ui.components.TabTitle
import io.github.auborddulit.dirtyhurry.ui.components.TonalButton
import io.github.auborddulit.dirtyhurry.ui.components.approachText

@Composable
fun DepartsScreen(viewModel: NearbyViewModel, onOpenStop: (Place) -> Unit, onMap: () -> Unit) {
    val nearby by viewModel.nearby.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = Kit.couleurs

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.onPermissionResult(context, result.values.any { it })
    }
    LaunchedEffect(Unit) { viewModel.onOpen(context) }

    Column(Modifier.fillMaxSize()) {
        TabTitle(stringResource(R.string.departures_title))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            OutlinedTextField(
                value = search.query,
                onValueChange = viewModel::onQuery,
                label = { Text(stringResource(R.string.departures_field)) },
                placeholder = { Text(stringResource(R.string.departures_placeholder)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            if (search.query.trim().length >= 2) {
                Column {
                    when {
                        search.failed -> ErrorState(cause = search.cause, onRetry = { viewModel.onQuery(search.query) })
                        search.places.isEmpty() && search.loading -> LoadingBanner(stringResource(R.string.loading_search))
                        search.places.isEmpty() -> EmptyState(stringResource(R.string.departures_no_stop))
                        else -> search.places.forEach { place -> PlaceRow(place, onClick = { onOpenStop(place) }) }
                    }
                }
            } else {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(stringResource(R.string.nearby_title), Modifier.weight(1f))
                        if (nearby is NearbyState.Loaded) {
                            SecondaryButton(stringResource(R.string.nearby_map), onClick = onMap, icon = AppIcons.Map)
                        }
                    }
                    when (val state = nearby) {
                        NearbyState.NeedsPermission -> Explanation(
                            text = stringResource(R.string.nearby_explain),
                            action = stringResource(R.string.nearby_enable),
                            onAction = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
                                )
                            },
                        )
                        NearbyState.Denied -> Explanation(
                            text = stringResource(R.string.nearby_denied),
                            action = stringResource(R.string.nearby_open_settings),
                            onAction = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            },
                        )
                        NearbyState.LocationOff -> Explanation(
                            text = stringResource(R.string.nearby_location_off),
                            action = stringResource(R.string.action_retry),
                            onAction = { viewModel.load(context) },
                        )
                        NearbyState.NoPosition -> Explanation(
                            text = stringResource(R.string.nearby_no_position),
                            action = stringResource(R.string.action_retry),
                            onAction = { viewModel.load(context) },
                        )
                        NearbyState.Locating -> LoadingBanner(
                            stringResource(R.string.nearby_locating), Modifier.padding(top = 12.dp),
                        )
                        is NearbyState.Failed -> ErrorState(cause = state.cause, onRetry = { viewModel.load(context) })
                        is NearbyState.Loaded ->
                            if (state.stops.isEmpty()) {
                                EmptyState(stringResource(R.string.nearby_empty))
                            } else {
                                state.stops.forEach { stop -> NearbyRow(stop, onClick = { onOpenStop(stop.place) }) }
                            }
                    }
                }
            }
        }
    }
}

@Composable
private fun Explanation(text: String, action: String, onAction: () -> Unit) {
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Kit.couleurs.texteSecondaire)
        TonalButton(action, onClick = onAction)
    }
}

@Composable
fun NearbyRow(stop: NearbyStop, onClick: () -> Unit) {
    val c = Kit.couleurs
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick, role = Role.Button).semantics(mergeDescendants = true) { }) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(stop.place.name, style = MaterialTheme.typography.bodyLarge)
                Text(approachText(stop.distanceMeters), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                stop.lines.orEmpty().take(3).forEach { LineBadge(it) }
            }
        }
        HorizontalDivider(color = c.separateur)
    }
}
