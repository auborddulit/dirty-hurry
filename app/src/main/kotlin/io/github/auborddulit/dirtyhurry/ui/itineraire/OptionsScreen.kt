// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.itineraire

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.data.Store
import io.github.auborddulit.dirtyhurry.model.ModeFilter
import io.github.auborddulit.dirtyhurry.model.TransferComfort
import io.github.auborddulit.dirtyhurry.model.TripOptions
import io.github.auborddulit.dirtyhurry.model.TripPreference
import io.github.auborddulit.dirtyhurry.ui.components.AppIcons
import io.github.auborddulit.dirtyhurry.ui.components.ScreenHeader
import io.github.auborddulit.dirtyhurry.ui.components.SectionTitle
import io.github.auborddulit.dirtyhurry.ui.components.preferenceLabelRes

private data class ModeRow(val mode: ModeFilter, val icon: ImageVector, val title: Int, val subtitle: Int?)

private val trainRows = listOf(
    ModeRow(ModeFilter.HIGH_SPEED, AppIcons.Train, R.string.mode_high_speed, R.string.mode_high_speed_examples),
    ModeRow(ModeFilter.INTERCITY, AppIcons.Train, R.string.mode_intercity, R.string.mode_intercity_examples),
    ModeRow(ModeFilter.REGIONAL, AppIcons.Train, R.string.mode_regional, R.string.mode_regional_examples),
)

private val transitRows = listOf(
    ModeRow(ModeFilter.COACH, AppIcons.Bus, R.string.mode_coach, R.string.mode_coach_examples),
    ModeRow(ModeFilter.METRO, AppIcons.Train, R.string.mode_metro, null),
    ModeRow(ModeFilter.TRAM, AppIcons.Tram, R.string.mode_tram, null),
    ModeRow(ModeFilter.BUS, AppIcons.Bus, R.string.mode_bus, R.string.mode_bus_examples),
)

private val otherRows = listOf(
    ModeRow(ModeFilter.BIKE, AppIcons.Bike, R.string.mode_bike, R.string.mode_bike_examples),
)

/** Résumé du choix, affiché sur l'écran de recherche : « Tous les transports » ou « 5 transports sur 7 », puis le vélo. */
@Composable
fun modesSummary(modes: Set<ModeFilter>): String {
    val chosen = ModeFilter.normalize(modes)
    val count = ModeFilter.ALL_TRANSIT.count { it in chosen }
    val total = ModeFilter.ALL_TRANSIT.size
    val transit = when (count) {
        total -> stringResource(R.string.options_all_transit)
        0 -> stringResource(R.string.options_no_transit)
        else -> pluralStringResource(R.plurals.options_some_transit, count, count, total)
    }
    return if (ModeFilter.BIKE in chosen) stringResource(R.string.options_with_bike, transit) else transit
}

/** Résumé complet de la ligne « Options de trajet » : les modes, puis la préférence. */
@Composable
fun optionsSummary(options: TripOptions): String = stringResource(
    R.string.joined_with_dot,
    modesSummary(options.modes),
    stringResource(preferenceLabelRes(options.preference)).replaceFirstChar { it.lowercase() },
)

private val preferenceRows = listOf(
    TripPreference.FASTEST to R.string.preference_fastest,
    TripPreference.FEWEST_TRANSFERS to R.string.preference_fewest_transfers,
    TripPreference.LEAST_WALKING to R.string.preference_least_walking,
)

private val comfortRows = listOf(
    Triple(TransferComfort.TIGHT, R.string.transfers_tight, R.string.transfers_tight_detail),
    Triple(TransferComfort.NORMAL, R.string.transfers_normal, R.string.transfers_normal_detail),
    Triple(TransferComfort.RELAXED, R.string.transfers_relaxed, R.string.transfers_relaxed_detail),
)

/** Options de la recherche en cours, ouvertes depuis son formulaire. Elles ne changent pas les réglages généraux. */
@Composable
fun OptionsScreen(viewModel: TripSearchViewModel, onBack: () -> Unit) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    OptionsContent(form.options, R.string.options_scope_search, onChange = viewModel::setOptions, onBack = onBack)
}

/** Options de trajet générales, ouvertes depuis Réglages : chaque nouvelle recherche en part. */
@Composable
fun GeneralOptionsScreen(store: Store, onBack: () -> Unit) {
    val settings by store.settings.collectAsStateWithLifecycle()
    OptionsContent(
        settings.tripOptions,
        R.string.options_scope_general,
        onChange = { options -> store.updateSettings { it.with(options) } },
        onBack = onBack,
    )
}

/** La portée des choix ([scope]), la préférence, la marge aux correspondances, puis un interrupteur par mode. */
@Composable
private fun OptionsContent(options: TripOptions, scope: Int, onChange: (TripOptions) -> Unit, onBack: () -> Unit) {
    val c = Kit.couleurs
    val chosen = ModeFilter.normalize(options.modes)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.options_title), modesSummary(options.modes), onBack)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            Text(
                stringResource(scope),
                style = MaterialTheme.typography.bodyMedium,
                color = c.texteSecondaire,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
            SectionTitle(stringResource(R.string.options_preference), Modifier.padding(top = 12.dp, bottom = 4.dp))
            Column(Modifier.selectableGroup()) {
                preferenceRows.forEachIndexed { index, (preference, label) ->
                    if (index > 0) HorizontalDivider(color = c.separateur)
                    ChoiceRow(label, null, selected = options.preference == preference, onSelect = { onChange(options.copy(preference = preference)) })
                }
            }
            Text(
                stringResource(R.string.options_preference_note),
                style = MaterialTheme.typography.bodySmall,
                color = c.texteSecondaire,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            SectionTitle(stringResource(R.string.options_transfers), Modifier.padding(top = 12.dp, bottom = 4.dp))
            Column(Modifier.selectableGroup()) {
                comfortRows.forEachIndexed { index, (comfort, label, detail) ->
                    if (index > 0) HorizontalDivider(color = c.separateur)
                    ChoiceRow(label, detail, selected = options.comfort == comfort, onSelect = { onChange(options.copy(comfort = comfort)) })
                }
            }
            Text(
                stringResource(R.string.options_transfers_note),
                style = MaterialTheme.typography.bodySmall,
                color = c.texteSecondaire,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            listOf(
                R.string.options_trains to trainRows,
                R.string.options_transit to transitRows,
                R.string.options_other to otherRows,
            ).forEach { (title, rows) ->
                SectionTitle(stringResource(title), Modifier.padding(top = 12.dp, bottom = 4.dp))
                rows.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider(color = c.separateur)
                    ModeSwitchRow(row, checked = row.mode in chosen, onToggle = { onChange(options.toggled(row.mode)) })
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(
                stringResource(R.string.search_no_car),
                style = MaterialTheme.typography.bodySmall,
                color = c.texteSecondaire,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** Une ligne à choix unique, avec une explication dessous si [detail] est donné. */
@Composable
private fun ChoiceRow(label: Int, detail: Int?, selected: Boolean, onSelect: () -> Unit) {
    val c = Kit.couleurs
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = c.texte, unselectedColor = c.texteSecondaire),
        )
        Column(Modifier.weight(1f)) {
            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            if (detail != null) {
                Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
            }
        }
    }
}

@Composable
private fun ModeSwitchRow(row: ModeRow, checked: Boolean, onToggle: () -> Unit) {
    val c = Kit.couleurs
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() })
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(row.icon, contentDescription = null, tint = c.texte)
        Column(Modifier.weight(1f)) {
            Text(stringResource(row.title), style = MaterialTheme.typography.bodyLarge)
            if (row.subtitle != null) {
                Text(stringResource(row.subtitle), style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = c.accent,
                checkedThumbColor = c.surAccent,
                checkedBorderColor = c.accent,
                uncheckedTrackColor = c.carte,
                uncheckedThumbColor = c.texteAttenue,
                uncheckedBorderColor = c.texteAttenue,
            ),
        )
    }
}
