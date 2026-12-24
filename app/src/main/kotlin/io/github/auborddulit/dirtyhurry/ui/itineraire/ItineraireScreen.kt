// Dirty Hurry — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.dirtyhurry.ui.itineraire

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.dirtyhurry.R
import io.github.auborddulit.dirtyhurry.location.Locator
import io.github.auborddulit.dirtyhurry.model.Formats
import io.github.auborddulit.dirtyhurry.model.Place
import io.github.auborddulit.dirtyhurry.ui.components.AlertBox
import io.github.auborddulit.dirtyhurry.ui.components.ErrorState
import io.github.auborddulit.dirtyhurry.ui.components.LoadingBanner
import io.github.auborddulit.dirtyhurry.ui.components.AppIcons
import io.github.auborddulit.dirtyhurry.ui.components.PlaceNameDialog
import io.github.auborddulit.dirtyhurry.ui.components.PlaceRow
import io.github.auborddulit.dirtyhurry.ui.components.PrimaryButton
import io.github.auborddulit.dirtyhurry.ui.components.SecondaryButton
import io.github.auborddulit.dirtyhurry.ui.components.SectionTitle
import io.github.auborddulit.dirtyhurry.ui.components.Segmented
import io.github.auborddulit.dirtyhurry.ui.components.ShortcutRow
import io.github.auborddulit.dirtyhurry.ui.components.TabTitle
import io.github.auborddulit.dirtyhurry.ui.components.UnderlinedLink
import io.github.auborddulit.dirtyhurry.ui.components.appLocale
import io.github.auborddulit.dirtyhurry.ui.components.placeAddress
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
    val savedPlaces by viewModel.savedPlaces.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val positionName = stringResource(R.string.place_my_position)
    val positionDenied = stringResource(R.string.position_denied)
    val savePlaceHelp = stringResource(R.string.place_save_help)
    val placeSaved = stringResource(R.string.place_saved)
    var naming by remember { mutableStateOf<Place?>(null) }
    var positionField by remember { mutableStateOf<Field?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.onPositionAsked()
        val field = positionField
        positionField = null
        if (result.values.any { it } && field != null) viewModel.pickPosition(field, positionName) else onMessage(positionDenied)
    }
    val focusManager = LocalFocusManager.current
    val c = Kit.couleurs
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

    fun usePosition(field: Field) {
        focusManager.clearFocus()
        if (Locator.hasPermission(context)) {
            viewModel.pickPosition(field, positionName)
        } else {
            positionField = field
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
            )
        }
    }

    // Recherche demandée par une autre application : le curseur va dans le champ encore vide,
    // et la recherche part dès que les deux lieux sont choisis.
    val fromLink by viewModel.fromLink.collectAsStateWithLifecycle()
    val fromFocus = remember { FocusRequester() }
    val toFocus = remember { FocusRequester() }
    val fieldToFill = when {
        !fromLink -> null
        form.from != null && form.to == null && form.toText.isEmpty() -> Field.TO
        form.to != null && form.from == null && form.fromText.isEmpty() -> Field.FROM
        else -> null
    }
    LaunchedEffect(fieldToFill) {
        // Si le curseur y était déjà, le champ ne signale rien : on affiche ses propositions nous-mêmes.
        fieldToFill?.let(viewModel::onFocus)
        when (fieldToFill) {
            Field.FROM -> fromFocus.requestFocus()
            Field.TO -> toFocus.requestFocus()
            else -> Unit
        }
    }
    // Gare du lien que le serveur ne connaît pas : le curseur y va, l'encadré explique.
    val linkPast by viewModel.linkPast.collectAsStateWithLifecycle()
    val linkUnknown by viewModel.linkUnknown.collectAsStateWithLifecycle()
    val unknownField = listOf(Field.FROM, Field.TO).firstOrNull { it in linkUnknown }
    LaunchedEffect(unknownField, suggestions.field == null) {
        when (unknownField) {
            Field.FROM -> fromFocus.requestFocus()
            Field.TO -> toFocus.requestFocus()
            else -> Unit
        }
    }
    // Heure déjà passée : la recherche attend un geste de l'utilisateur.
    val linkReady = fromLink && linkPast == null && form.from != null && form.to != null
    LaunchedEffect(linkReady) {
        if (linkReady) launchSearch()
    }

    val activeField = suggestions.field
    val activeText = activeField?.let(form::text).orEmpty()
    val activePlace = activeField?.let(form::place)
    // Gare inconnue du lien : tant que le nom n'est pas modifié, l'encadré remplace la liste (vide).
    val activeIsUnknown = activeField != null && activeField in linkUnknown
    val showSuggestions = activeField != null && activePlace == null && activeText.trim().length >= 2 && !activeIsUnknown
    // Champ Départ ou Arrivée touché mais encore vide : « Ma position » et les lieux enregistrés sont proposés.
    val showShortcuts = activeField != null && activeField != Field.VIA && activePlace == null && !showSuggestions && !activeIsUnknown

    naming?.let { place ->
        PlaceNameDialog(
            title = stringResource(R.string.place_save_title),
            address = placeAddress(place),
            initialName = savedPlaces.firstOrNull { it.key == place.key }?.name.orEmpty(),
            onSave = { name ->
                viewModel.savePlace(name, place)
                naming = null
                onMessage(placeSaved)
            },
            onDismiss = { naming = null },
        )
    }

    Column(Modifier.fillMaxSize()) {
        TabTitle(stringResource(R.string.search_title))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        OutlinedTextField(
                            value = form.fromText,
                            onValueChange = { viewModel.onText(Field.FROM, it) },
                            label = { Text(stringResource(R.string.search_from)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            // Champ vide : partir de ma position en un geste. Rempli : la croix le vide.
                            trailingIcon = {
                                if (form.fromText.isEmpty()) {
                                    IconButton(onClick = { usePosition(Field.FROM) }, modifier = Modifier.size(48.dp)) {
                                        Icon(AppIcons.Target, contentDescription = stringResource(R.string.search_from_position))
                                    }
                                } else {
                                    ClearButton(stringResource(R.string.search_clear_from)) {
                                        viewModel.clear(Field.FROM)
                                        fromFocus.requestFocus()
                                    }
                                }
                            },
                            // « Ma position » choisie : l'app dit qu'elle l'enverra au serveur.
                            supportingText = if (form.from?.here == true) {
                                { Text(stringResource(R.string.place_my_position_note)) }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth().focusRequester(fromFocus).onFocusChanged { if (it.isFocused) viewModel.onFocus(Field.FROM) },
                        )
                        if (form.viaOpen) {
                            OutlinedTextField(
                                value = form.viaText,
                                onValueChange = { viewModel.onText(Field.VIA, it) },
                                label = { Text(stringResource(R.string.search_via)) },
                                supportingText = { Text(stringResource(R.string.search_via_hint)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                trailingIcon = {
                                    IconButton(onClick = { viewModel.setViaOpen(false) }, modifier = Modifier.size(48.dp)) {
                                        Icon(AppIcons.Close, contentDescription = stringResource(R.string.search_via_remove))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) viewModel.onFocus(Field.VIA) },
                            )
                        }
                        OutlinedTextField(
                            value = form.toText,
                            onValueChange = { viewModel.onText(Field.TO, it) },
                            label = { Text(stringResource(R.string.search_to)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { launchSearch() }),
                            trailingIcon = if (form.toText.isNotEmpty()) {
                                {
                                    ClearButton(stringResource(R.string.search_clear_to)) {
                                        viewModel.clear(Field.TO)
                                        toFocus.requestFocus()
                                    }
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth().focusRequester(toFocus).onFocusChanged { if (it.isFocused) viewModel.onFocus(Field.TO) },
                        )
                    }
                    OutlinedIconButton(
                        onClick = { viewModel.swap() },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, c.texteAttenue),
                    ) {
                        Icon(AppIcons.Swap, contentDescription = stringResource(R.string.search_swap))
                    }
                }
                // « Passer par », rarement utile, n'est qu'un lien sous les champs ; touché, il ouvre son champ.
                if (!form.viaOpen && !showSuggestions && !showShortcuts) ViaLink { viewModel.setViaOpen(true) }
            }

            if (showSuggestions) {
                Column {
                    // Les lieux enregistrés dont le nom correspond passent avant les réponses du serveur.
                    if (activeField != Field.VIA) {
                        savedPlaces.filter { matches(it.name, activeText) }.forEach { saved ->
                            ShortcutRow(AppIcons.StarFilled, saved.name, placeAddress(saved.place), onClick = {
                                viewModel.pickSaved(activeField, saved)
                                focusManager.clearFocus()
                            })
                        }
                    }
                    when {
                        suggestions.failed -> ErrorState(
                            cause = suggestions.cause,
                            onRetry = { viewModel.onText(activeField, activeText) },
                        )
                        suggestions.places.isEmpty() && suggestions.loading -> LoadingBanner(stringResource(R.string.loading_search))
                        suggestions.places.isEmpty() -> Text(
                            stringResource(R.string.search_no_place),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.texteSecondaire,
                        )
                        else -> suggestions.places.take(8).forEach { place ->
                            PlaceRow(
                                place,
                                onClick = {
                                    viewModel.pick(activeField, place)
                                    focusManager.clearFocus()
                                },
                                trailing = if (activeField == Field.VIA) null else {
                                    {
                                        val saved = savedPlaces.firstOrNull { it.key == place.key }
                                        IconButton(onClick = { naming = place }, modifier = Modifier.size(48.dp)) {
                                            Icon(
                                                if (saved != null) AppIcons.StarFilled else AppIcons.Star,
                                                contentDescription = if (saved != null) {
                                                    stringResource(R.string.place_saved_as, saved.name)
                                                } else {
                                                    stringResource(R.string.place_save_this, place.name)
                                                },
                                                tint = c.texte,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            } else {
                if (showShortcuts && activeField != null) {
                    Column {
                        ShortcutRow(
                            AppIcons.Target,
                            positionName,
                            stringResource(R.string.place_my_position_note),
                            onClick = { usePosition(activeField) },
                        )
                        savedPlaces.forEach { saved ->
                            ShortcutRow(AppIcons.StarFilled, saved.name, placeAddress(saved.place), onClick = {
                                viewModel.pickSaved(activeField, saved)
                                focusManager.clearFocus()
                            })
                        }
                        ShortcutRow(AppIcons.Plus, stringResource(R.string.place_save_new), null, onClick = { onMessage(savePlaceHelp) })
                        if (!form.viaOpen) ViaLink { viewModel.setViaOpen(true) }
                    }
                }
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
                        icon = AppIcons.Clock,
                    )
                }
                if (whenPanelOpen) {
                    WhenPanel(dateTime = form.dateTime, onChange = viewModel::setDateTime)
                }
                linkPast?.let { now ->
                    AlertBox(
                        stringResource(R.string.link_past, now.format(DateTimeFormatter.ofPattern("HH:mm"))),
                        actionText = stringResource(R.string.link_past_now),
                        onAction = viewModel::departNow,
                    )
                }
                listOf(Field.FROM, Field.TO).filter { it in linkUnknown }.forEach { field ->
                    AlertBox(
                        stringResource(
                            R.string.link_unknown_station,
                            form.text(field),
                            stringResource(if (field == Field.FROM) R.string.search_from else R.string.search_to),
                        ),
                    )
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.carte)
                        .clickable(onClick = onOptions, role = Role.Button)
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.options_title), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            optionsSummary(form.modes, settings.preference),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.texteSecondaire,
                        )
                    }
                    Icon(AppIcons.ChevronRight, contentDescription = null, tint = c.texteSecondaire)
                }

                PrimaryButton(
                    stringResource(R.string.search_action),
                    onClick = { launchSearch() },
                    icon = AppIcons.Search,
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
                                Icon(AppIcons.History, contentDescription = null, tint = c.texteSecondaire)
                                val route = stringResource(R.string.route_from_to, recent.from.name, recent.to.name)
                                val via = recent.via
                                Text(
                                    if (via == null) route
                                    else stringResource(R.string.joined_with_dot, route, stringResource(R.string.results_via, via.name)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            HorizontalDivider(color = c.separateur)
                        }
                    }
                }
            }
        }
    }
}

/** Croix d'un champ rempli : elle le vide et y remet le curseur. */
@Composable
private fun ClearButton(label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(AppIcons.Close, contentDescription = label)
    }
}

/** Lien souligné « Passer par un arrêt ». */
@Composable
private fun ViaLink(onClick: () -> Unit) {
    UnderlinedLink(stringResource(R.string.search_via_add), AppIcons.Plus, onClick = onClick)
}

/** Pour retrouver les lieux enregistrés dont le nom contient ce qui est tapé. */
private fun matches(name: String, typed: String): Boolean = name.contains(typed.trim(), ignoreCase = true)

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

/**
 * Jour marqué à l'ouverture du calendrier : le jour affiché s'il fait partie des années que le calendrier
 * connaît, sinon [today]. Une date plus lointaine ferait planter le calendrier (ticket n° 30).
 */
@OptIn(ExperimentalMaterial3Api::class)
internal fun pickerStartDate(shown: LocalDate, today: LocalDate, years: IntRange = DatePickerDefaults.YearRange): LocalDate =
    if (shown.year in years) shown else today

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
    val dateSpoken = stringResource(R.string.a11y_labelled, dateLabel, dateText)
    val timeSpoken = stringResource(R.string.a11y_labelled, timeLabel, timeText)

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        SecondaryButton(
            dateText,
            onClick = { pickDate = true },
            modifier = Modifier.weight(1f).semantics { contentDescription = dateSpoken },
        )
        SecondaryButton(
            timeText,
            onClick = { pickTime = true },
            modifier = Modifier.weight(1f).semantics { contentDescription = timeSpoken },
        )
        TextButton(onClick = { onChange(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.search_now), color = Kit.couleurs.texte)
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = pickerStartDate(current.toLocalDate(), Formats.localDate(System.currentTimeMillis() / 1000))
                .atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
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
                }) { Text(stringResource(R.string.action_ok), color = Kit.couleurs.texte) }
            },
            dismissButton = {
                TextButton(onClick = { pickDate = false }) {
                    Text(stringResource(R.string.action_cancel), color = Kit.couleurs.texte)
                }
            },
        ) {
            // En paysage, le calendrier dépasse la hauteur de l'écran : il défile pour garder « OK » atteignable.
            Box(Modifier.verticalScroll(rememberScrollState())) { DatePicker(state = state) }
        }
    }

    if (pickTime) {
        val state = rememberTimePickerState(initialHour = current.hour, initialMinute = current.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(LocalDateTime.of(current.toLocalDate(), LocalTime.of(state.hour, state.minute)))
                    pickTime = false
                }) { Text(stringResource(R.string.action_ok), color = Kit.couleurs.texte) }
            },
            dismissButton = {
                TextButton(onClick = { pickTime = false }) {
                    Text(stringResource(R.string.action_cancel), color = Kit.couleurs.texte)
                }
            },
            // En paysage, le cadran dépasse la hauteur de l'écran : il défile pour garder les boutons atteignables.
            text = {
                Box(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
                    TimePicker(state = state)
                }
            },
        )
    }
}
