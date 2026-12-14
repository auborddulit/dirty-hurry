// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.itineraire

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.ui.components.LoadingBanner
import io.github.auborddulit.padpermi.ui.components.PadIcons
import io.github.auborddulit.padpermi.ui.components.PlaceRow
import io.github.auborddulit.padpermi.ui.components.PrimaryButton
import io.github.auborddulit.padpermi.ui.components.SecondaryButton
import io.github.auborddulit.padpermi.ui.components.SectionTitle
import io.github.auborddulit.padpermi.ui.components.Segmented
import io.github.auborddulit.padpermi.ui.components.TabTitle
import io.github.auborddulit.padpermi.ui.components.appLocale
import io.github.auborddulit.padpermi.ui.theme.Pad
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItineraireScreen(
    viewModel: TripSearchViewModel,
    onOptions: () -> Unit,
    onSearch: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val recents by viewModel.recents.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val c = Pad.colors
    var whenPanelOpen by rememberSaveable { mutableStateOf(false) }
    val missingPlaces = stringResource(R.string.search_missing_places)

    fun launchSearch() {
        focusManager.clearFocus()
        if (!viewModel.canSearch()) {
            onMessage(missingPlaces)
        } else {
            viewModel.search()
            onSearch()
        }
    }

    val activeField = suggestions.field
    val activeText = when (activeField) {
        Field.FROM -> form.fromText
        Field.TO -> form.toText
        null -> ""
    }
    val activePlace = when (activeField) {
        Field.FROM -> form.from
        Field.TO -> form.to
        null -> null
    }
    val showSuggestions = activeField != null && activePlace == null && activeText.trim().length >= 2

    Column(Modifier.fillMaxSize()) {
        TabTitle(stringResource(R.string.search_title))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedTextField(
                        value = form.fromText,
                        onValueChange = { viewModel.onText(Field.FROM, it) },
                        label = { Text(stringResource(R.string.search_from)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) viewModel.onFocus(Field.FROM) },
                    )
                    OutlinedTextField(
                        value = form.toText,
                        onValueChange = { viewModel.onText(Field.TO, it) },
                        label = { Text(stringResource(R.string.search_to)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { launchSearch() }),
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) viewModel.onFocus(Field.TO) },
                    )
                }
                OutlinedIconButton(
                    onClick = { viewModel.swap() },
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, c.outline),
                ) {
                    Icon(PadIcons.Swap, contentDescription = stringResource(R.string.search_swap))
                }
            }

            if (showSuggestions) {
                Column {
                    when {
                        suggestions.failed -> Text(
                            stringResource(R.string.error_offline),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        suggestions.places.isEmpty() && suggestions.loading -> LoadingBanner(stringResource(R.string.loading_search))
                        suggestions.places.isEmpty() -> Text(
                            stringResource(R.string.search_no_place),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant,
                        )
                        else -> suggestions.places.take(8).forEach { place ->
                            PlaceRow(place, onClick = {
                                viewModel.pick(activeField, place)
                                focusManager.clearFocus()
                            })
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Segmented(
                        options = listOf(
                            false to stringResource(R.string.search_depart),
                            true to stringResource(R.string.search_arrive),
                        ),
                        selected = form.arriveBy,
                        onSelect = viewModel::setArriveBy,
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = whenLabel(form.dateTime),
                        onClick = { whenPanelOpen = !whenPanelOpen },
                        icon = PadIcons.Clock,
                    )
                }
                if (whenPanelOpen) {
                    WhenPanel(dateTime = form.dateTime, onChange = viewModel::setDateTime)
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.card)
                        .clickable(onClick = onOptions, role = Role.Button)
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.options_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            modesSummary(form.modes),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant,
                        )
                    }
                    Icon(PadIcons.ChevronRight, contentDescription = null, tint = c.onSurfaceVariant)
                }

                PrimaryButton(
                    stringResource(R.string.search_action),
                    onClick = { launchSearch() },
                    icon = PadIcons.Search,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (recents.isNotEmpty()) {
                    Column {
                        SectionTitle(stringResource(R.string.search_recents))
                        recents.forEach { recent ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .clickable(role = Role.Button) {
                                        viewModel.openRecent(recent)
                                        onSearch()
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Icon(PadIcons.History, contentDescription = null, tint = c.onSurfaceVariant)
                                Text(
                                    stringResource(R.string.route_from_to, recent.from.name, recent.to.name),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            HorizontalDivider(color = c.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

/** « Maintenant », « Auj. 17:30 » ou « 14 déc. 17:30 ». */
@Composable
private fun whenLabel(dateTime: LocalDateTime?): String {
    if (dateTime == null) return stringResource(R.string.search_now)
    val today = Formats.localDate(System.currentTimeMillis() / 1000)
    val time = dateTime.format(DateTimeFormatter.ofPattern("HH:mm"))
    return if (dateTime.toLocalDate() == today) {
        stringResource(R.string.search_today_at, time)
    } else {
        stringResource(R.string.search_day_at, dateTime.format(DateTimeFormatter.ofPattern("d MMM", appLocale())), time)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhenPanel(dateTime: LocalDateTime?, onChange: (LocalDateTime?) -> Unit) {
    val current = dateTime ?: Formats.localDateTime(System.currentTimeMillis() / 1000).withSecond(0).withNano(0)
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val dateText = current.format(DateTimeFormatter.ofPattern("EEE d MMM", appLocale()))
    val timeText = current.format(DateTimeFormatter.ofPattern("HH:mm"))
    val dateLabel = stringResource(R.string.search_date)
    val timeLabel = stringResource(R.string.search_time)

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SecondaryButton(
            dateText,
            onClick = { pickDate = true },
            modifier = Modifier.weight(1f).semantics { contentDescription = "$dateLabel : $dateText" },
        )
        SecondaryButton(
            timeText,
            onClick = { pickTime = true },
            modifier = Modifier.weight(1f).semantics { contentDescription = "$timeLabel : $timeText" },
        )
        TextButton(onClick = { onChange(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.search_now), color = Pad.colors.onSurface)
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = current.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        val date: LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onChange(LocalDateTime.of(date, current.toLocalTime()))
                    }
                    pickDate = false
                }) { Text(stringResource(R.string.action_ok), color = Pad.colors.onSurface) }
            },
            dismissButton = {
                TextButton(onClick = { pickDate = false }) {
                    Text(stringResource(R.string.action_cancel), color = Pad.colors.onSurface)
                }
            },
        ) { DatePicker(state = state) }
    }

    if (pickTime) {
        val state = rememberTimePickerState(initialHour = current.hour, initialMinute = current.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(LocalDateTime.of(current.toLocalDate(), LocalTime.of(state.hour, state.minute)))
                    pickTime = false
                }) { Text(stringResource(R.string.action_ok), color = Pad.colors.onSurface) }
            },
            dismissButton = {
                TextButton(onClick = { pickTime = false }) {
                    Text(stringResource(R.string.action_cancel), color = Pad.colors.onSurface)
                }
            },
            text = { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TimePicker(state = state) } },
        )
    }
}
