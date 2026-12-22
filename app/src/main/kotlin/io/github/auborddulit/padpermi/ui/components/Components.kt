// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.auborddulit.kit.Kit
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.model.Connections
import io.github.auborddulit.padpermi.model.Delays
import io.github.auborddulit.padpermi.model.Departure
import io.github.auborddulit.padpermi.model.Formats
import io.github.auborddulit.padpermi.model.Itinerary
import io.github.auborddulit.padpermi.model.ItineraryStatus
import io.github.auborddulit.padpermi.model.Leg
import io.github.auborddulit.padpermi.model.Line
import io.github.auborddulit.padpermi.model.Place
import io.github.auborddulit.padpermi.model.RealtimeStatus
import io.github.auborddulit.padpermi.model.StatusKind
import io.github.auborddulit.padpermi.model.VehicleKind
import io.github.auborddulit.padpermi.motis.ErrorCause
import kotlinx.coroutines.delay

// ----- Mascotte et logo

@Composable
fun Mascot(size: Dp, modifier: Modifier = Modifier, tint: Color = Kit.couleurs.texte) {
    Icon(PadIcons.Mascot, contentDescription = null, tint = tint, modifier = modifier.size(size))
}

@Composable
fun Wordmark(height: Dp, modifier: Modifier = Modifier) {
    Icon(
        PadIcons.Wordmark,
        contentDescription = stringResource(R.string.app_name),
        tint = Kit.couleurs.texte,
        modifier = modifier.height(height).width(height * (826f / 208f)),
    )
}

// ----- Titres

/** Grand titre des trois onglets. */
@Composable
fun TabTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
    )
}

/**
 * En-tête des écrans ouverts depuis un onglet : la flèche de retour, le titre et les [actions] (boutons à icône)
 * sur une même ligne, le sous-titre sous le titre. Un titre long passe à la ligne, jamais coupé.
 * [onEdit] rend le titre touchable, avec un crayon, pour modifier ce qu'il résume ; [editLabel] le dit au lecteur d'écran.
 * [subtitleBelow] : le sous-titre passe sous toute la ligne, aligné sur le titre (détail d'un trajet, où les boutons
 * prennent la place).
 * [caption] : une ligne en petit gris entre le titre et le sous-titre (le jour du trajet dans le détail), dite au
 * lecteur d'écran par [captionSpoken] quand il est donné.
 */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onEdit: (() -> Unit)? = null,
    editLabel: String? = null,
    subtitleBelow: Boolean = false,
    caption: String? = null,
    captionSpoken: String? = null,
    actions: @Composable () -> Unit = {},
) {
    val c = Kit.couleurs
    val subtitleText: @Composable () -> Unit = {
        if (!caption.isNullOrBlank()) {
            Text(
                caption,
                style = MaterialTheme.typography.bodyMedium,
                color = c.texteSecondaire,
                modifier = if (captionSpoken == null) Modifier else Modifier.semantics { contentDescription = captionSpoken },
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
        }
    }
    val hasBelow = !subtitle.isNullOrBlank() || !caption.isNullOrBlank()
    Column(modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
        // Haut aligné : quand le titre passe à la ligne, la flèche et les boutons restent face à sa première ligne.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(PadIcons.Back, contentDescription = stringResource(R.string.action_back))
            }
            if (onEdit != null) {
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClickLabel = editLabel, role = Role.Button, onClick = onEdit)
                        .heightIn(min = 48.dp)
                        .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                        if (!subtitleBelow) subtitleText()
                    }
                    Icon(PadIcons.Pencil, contentDescription = null, modifier = Modifier.size(22.dp), tint = c.texteSecondaire)
                }
            } else {
                Column(
                    Modifier.weight(1f).heightIn(min = 48.dp).padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    if (!subtitleBelow) subtitleText()
                }
            }
            actions()
        }
        if (subtitleBelow && hasBelow) {
            Column(Modifier.padding(start = 52.dp, end = 12.dp, bottom = 4.dp)) { subtitleText() }
        }
    }
}

/**
 * Étoile de favori d'un en-tête : pleine quand l'élément est en favori, en contour sinon.
 * Le lecteur d'écran dit l'action : « Ajouter aux favoris » ou « Retirer des favoris ».
 */
@Composable
fun FavoriteStarButton(isFavorite: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        Icon(
            if (isFavorite) PadIcons.StarFilled else PadIcons.Star,
            contentDescription = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
            tint = Kit.couleurs.texte,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = Kit.couleurs.texteSecondaire,
        modifier = modifier.semantics { heading() },
    )
}

// ----- Colonne des heures

/**
 * Largeur de la colonne des heures d'une frise : 48 dp, ou davantage quand la police agrandie du téléphone
 * ne loge plus « 00:00 » sur une ligne. Mesurée sur un modèle plutôt que sur chaque heure, pour que toutes
 * les lignes d'une frise gardent la même largeur et que le trait reste aligné.
 */
@Composable
fun timeColumnWidth(style: TextStyle, minWidth: Dp = 48.dp): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val measured = remember(style, density, measurer) {
        with(density) { measurer.measure("00:00", style, maxLines = 1, softWrap = false).size.width.toDp() }
    }
    return maxOf(minWidth, measured)
}

// ----- Pastille de ligne

/**
 * Numéro de ligne dans une pastille foncée à coins de 6 ;
 * modes sans numéro (tram, marche, vélo…) dans une pastille à contour.
 */
@Composable
fun LineBadge(line: Line?, kind: VehicleKind = line?.kind ?: VehicleKind.OTHER, modifier: Modifier = Modifier) {
    val spoken = if (line != null) lineName(line) else kindName(kind)
    val label = line?.label.orEmpty()
    val filled = label.isNotBlank() &&
        kind in setOf(VehicleKind.TRAIN, VehicleKind.COACH, VehicleKind.BUS, VehicleKind.OTHER)
    val c = Kit.couleurs
    if (filled) {
        Box(
            modifier
                .defaultMinSize(minWidth = 40.dp, minHeight = 24.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(c.texte)
                .padding(horizontal = 8.dp)
                .clearAndSetSemantics { contentDescription = spoken },
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = c.fond, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    } else {
        Box(
            modifier
                .heightIn(min = 24.dp)
                .border(1.dp, c.texteAttenue, RoundedCornerShape(12.dp))
                .padding(horizontal = 8.dp)
                .clearAndSetSemantics { contentDescription = spoken },
            contentAlignment = Alignment.Center,
        ) {
            Text(spoken, color = c.texte, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

// ----- États du temps réel

/** Seuls le retard et la suppression ont une couleur, le rouge d'erreur du kit : « à l'heure » s'écrit en couleur du texte. */
@Composable
fun statusColor(kind: StatusKind): Color = when (kind) {
    StatusKind.ON_TIME -> Kit.couleurs.texte
    StatusKind.LATE, StatusKind.CANCELLED -> Kit.couleurs.erreur
    StatusKind.THEORETICAL -> Kit.couleurs.texteSecondaire
}

/** La couleur ne porte jamais seule l'information : chaque état a son texte. */
@Composable
fun StatusLabel(status: RealtimeStatus, modifier: Modifier = Modifier) {
    val spoken = statusSpoken(status)
    Text(
        statusText(status),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (status.kind == StatusKind.THEORETICAL) FontWeight.Normal else FontWeight.Medium,
        color = statusColor(status.kind),
        maxLines = 1,
        modifier = modifier.semantics { contentDescription = spoken },
    )
}

@Composable
fun ItineraryStatusLabel(status: ItineraryStatus, modifier: Modifier = Modifier) {
    Text(
        itineraryStatusText(status),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (status.kind == StatusKind.THEORETICAL) FontWeight.Normal else FontWeight.Medium,
        color = statusColor(status.kind),
        textAlign = TextAlign.End,
        modifier = modifier,
    )
}

/** Phrase complète d'un passage pour le lecteur d'écran. */
@Composable
fun departureSpoken(departure: Departure, now: Long = System.currentTimeMillis() / 1000): String {
    val minutes = if (departure.status.kind == StatusKind.CANCELLED) null else Formats.minutesUntil(departure.time, now)
    val base = stringResource(
        R.string.a11y_departure,
        lineName(departure.line),
        departure.destination,
        if (minutes != null) stringResource(R.string.a11y_departure_in_minutes, minutes, Formats.hourMinute(departure.time))
        else Formats.hourMinute(departure.time),
        statusSpoken(departure.status),
    )
    val withSchedule = if (departure.status.kind == StatusKind.LATE) {
        base + stringResource(R.string.a11y_scheduled_at, Formats.hourMinute(departure.scheduledTime))
    } else {
        base
    }
    val track = departure.track ?: return withSchedule
    return stringResource(R.string.a11y_with_track, withSchedule, trackText(departure.line.kind, track))
}

/** L'heure qu'il est, en secondes, relue régulièrement pour tenir à jour les « dans 5 min ». */
@Composable
fun rememberNowSeconds(periodMillis: Long = 15_000L): Long {
    val now by produceState(System.currentTimeMillis() / 1000) {
        while (true) {
            delay(periodMillis)
            value = System.currentTimeMillis() / 1000
        }
    }
    return now
}

/**
 * Heure d'un départ, toujours à gauche : l'heure prévue barrée dessous en cas de retard. Le compte à rebours
 * est à droite (voir [DepartureCountdown]).
 */
@Composable
private fun DepartureTime(departure: Departure, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    val status = departure.status
    val troubled = status.kind == StatusKind.LATE || status.kind == StatusKind.CANCELLED
    Column(modifier) {
        Text(
            Formats.hourMinute(departure.time),
            style = MaterialTheme.typography.titleMedium,
            color = if (troubled) c.erreur else c.texte,
            textDecoration = if (status.kind == StatusKind.CANCELLED) TextDecoration.LineThrough else null,
            maxLines = 1,
            softWrap = false,
        )
        if (status.kind == StatusKind.LATE) {
            Text(
                Formats.hourMinute(departure.scheduledTime),
                style = MaterialTheme.typography.bodySmall,
                color = c.texteSecondaire,
                textDecoration = TextDecoration.LineThrough,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Style du compte à rebours « dans 28 min » : en gras, un cran au-dessus de l'état. */
@Composable
private fun countdownStyle(): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)

/**
 * Partie droite d'une ligne de départ : « dans 28 min » en gras (à moins d'une heure du départ ; jamais pour un
 * départ supprimé), puis l'état dessous. Au-delà d'une heure, l'état seul.
 */
@Composable
private fun DepartureCountdown(
    departure: Departure,
    now: Long,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.End,
) {
    val c = Kit.couleurs
    val minutes = if (departure.status.kind == StatusKind.CANCELLED) null else Formats.minutesUntil(departure.time, now)
    Column(modifier, horizontalAlignment = horizontalAlignment) {
        if (minutes != null) {
            Text(
                stringResource(R.string.departure_in_minutes, minutes),
                style = countdownStyle(),
                color = if (departure.status.kind == StatusKind.LATE) c.erreur else c.texte,
                maxLines = 1,
                softWrap = false,
            )
        }
        StatusLabel(departure.status)
    }
}

/**
 * Largeur de la colonne des heures d'une liste de départs : celle de « 00:00 ». Mesurée sur ce modèle plutôt que
 * sur chaque départ, pour que toutes les heures et toutes les pastilles de ligne d'une liste soient alignées,
 * avec ou sans compte à rebours ; elle grandit avec la police.
 */
@Composable
fun departureTimeWidth(): Dp = timeColumnWidth(MaterialTheme.typography.titleMedium)

/** Forme d'une ligne de départ, selon la place qu'elle a (la police agrandie en prend beaucoup). */
private enum class DepartureShape {
    /** Heure, numéro, destination et état sur une ligne. */
    INLINE,

    /** Heure, numéro et état sur une ligne ; la destination dessous. */
    DESTINATION_BELOW,

    /** Heure et numéro sur une ligne ; la destination, puis l'état, dessous. */
    ALL_BELOW,
}

/**
 * Forme d'une ligne de départ pour la largeur [maxWidth]. La largeur de la partie droite est celle du plus long
 * (« dans 59 min », « Supprimé », « +59 min »…), pour que toutes les lignes d'une liste prennent la même forme.
 */
@Composable
private fun departureShape(maxWidth: Dp, timeWidth: Dp): DepartureShape {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val statusStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
    val countdown = countdownStyle()
    val countdownText = stringResource(R.string.departure_in_minutes, 59)
    val badgeStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold)
    val statuses = listOf(
        statusText(RealtimeStatus(StatusKind.ON_TIME)),
        statusText(RealtimeStatus(StatusKind.LATE, 59)),
        statusText(RealtimeStatus(StatusKind.THEORETICAL)),
        statusText(RealtimeStatus(StatusKind.CANCELLED)),
    )
    val (status, badge) = remember(measurer, density, statuses, countdown, countdownText) {
        fun width(text: String, style: TextStyle) =
            with(density) { measurer.measure(text, style, maxLines = 1, softWrap = false).size.width.toDp() }
        maxOf(statuses.maxOf { width(it, statusStyle) }, width(countdownText, countdown)) to
            maxOf(40.dp, width("000", badgeStyle) + 16.dp)
    }
    // Écarts de 12 entre les colonnes ; au moins 72 pour lire la destination à côté.
    return when {
        maxWidth >= timeWidth + badge + status + 36.dp + 72.dp -> DepartureShape.INLINE
        maxWidth >= timeWidth + badge + status + 24.dp -> DepartureShape.DESTINATION_BELOW
        else -> DepartureShape.ALL_BELOW
    }
}

/** Destination d'un départ, barrée s'il est supprimé. */
@Composable
private fun DepartureDestination(departure: Departure, style: TextStyle, maxLines: Int, modifier: Modifier = Modifier) {
    Text(
        departure.destination,
        style = style,
        textDecoration = if (departure.status.kind == StatusKind.CANCELLED) TextDecoration.LineThrough else null,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/** Ligne de la liste des prochains départs d'un arrêt. */
@Composable
fun DepartureRow(
    departure: Departure,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis() / 1000,
    timeWidth: Dp = departureTimeWidth(),
) {
    val c = Kit.couleurs
    val spoken = departureSpoken(departure, now)
    val network = departure.line.network
    val kindAndNetwork = if (network.isBlank()) kindName(departure.line.kind)
    else stringResource(R.string.joined_with_dot, kindName(departure.line.kind), network)
    val track = departure.track
    val details = if (track == null) kindAndNetwork
    else stringResource(R.string.joined_with_dot, kindAndNetwork, trackText(departure.line.kind, track))
    Column(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val shape = departureShape(maxWidth, timeWidth)
            Column(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DepartureTime(departure, Modifier.width(timeWidth))
                    LineBadge(departure.line)
                    if (shape == DepartureShape.INLINE) {
                        Column(Modifier.weight(1f)) {
                            DepartureDestination(departure, MaterialTheme.typography.bodyLarge, maxLines = 2)
                            Text(details, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (shape != DepartureShape.ALL_BELOW) DepartureCountdown(departure, now)
                }
                if (shape != DepartureShape.INLINE) {
                    DepartureDestination(departure, MaterialTheme.typography.bodyLarge, maxLines = 3)
                    Text(details, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
                }
                if (shape == DepartureShape.ALL_BELOW) DepartureCountdown(departure, now, horizontalAlignment = Alignment.Start)
            }
        }
        HorizontalDivider(color = c.separateur)
    }
}

/** Version courte, pour les arrêts favoris de l'accueil. */
@Composable
fun DepartureCompactRow(
    departure: Departure,
    modifier: Modifier = Modifier,
    now: Long = System.currentTimeMillis() / 1000,
    timeWidth: Dp = departureTimeWidth(),
) {
    val spoken = departureSpoken(departure, now)
    BoxWithConstraints(modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken }) {
        val shape = departureShape(maxWidth, timeWidth)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DepartureTime(departure, Modifier.width(timeWidth))
                LineBadge(departure.line)
                if (shape == DepartureShape.INLINE) {
                    DepartureDestination(departure, MaterialTheme.typography.bodyMedium, maxLines = 2, modifier = Modifier.weight(1f))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (shape != DepartureShape.ALL_BELOW) DepartureCountdown(departure, now)
            }
            if (shape != DepartureShape.INLINE) DepartureDestination(departure, MaterialTheme.typography.bodyMedium, maxLines = 3)
            if (shape == DepartureShape.ALL_BELOW) DepartureCountdown(departure, now, horizontalAlignment = Alignment.Start)
        }
    }
}

// ----- Carte de trajet

/** Étapes à montrer dans le résumé : les transports, et les marches d'au moins dix minutes. */
fun summaryLegs(itinerary: Itinerary): List<Leg> {
    val shown = itinerary.legs.filter { it.isTransit || it.durationSeconds >= 600 }
    return shown.ifEmpty { itinerary.legs.take(1) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LegBadges(legs: List<Leg>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        legs.forEachIndexed { index, leg ->
            if (index > 0) {
                Text(
                    "›",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kit.couleurs.texteSecondaire,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
            LineBadge(leg.line, leg.kind)
        }
    }
}

@Composable
fun TripCard(
    itinerary: Itinerary,
    highlighted: Boolean,
    now: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Étiquettes gagnées par ce trajet : « Le plus rapide », « Moins de marche »… */
    labels: List<String> = emptyList(),
    /** Étiquette de la préférence, écrite en plein (fond encre, coche) sur le trajet conseillé. */
    recommendedLabel: String? = null,
) {
    val c = Kit.couleurs
    val status = Delays.itineraryStatus(itinerary.legs)
    val arrivalLate = itinerary.end - itinerary.scheduledEnd >= 60
    val recommended = stringResource(R.string.a11y_recommended)
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlighted) c.accentDoux else c.carte)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(16.dp)
            .semantics(mergeDescendants = true) { if (highlighted) stateDescription = recommended },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Heures en grand, « dans 12 min » à droite (à moins d'une heure du départ) ; si elles ne tiennent
            // pas côte à côte (police agrandie), le compte à rebours passe dessous.
            val minutes = Formats.minutesUntil(itinerary.start, now)
            SideOrBelow(gap = 12.dp, keepWhole = true) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.time_range, Formats.hourMinute(itinerary.start), Formats.hourMinute(itinerary.end)),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (arrivalLate) {
                        val planned = stringResource(R.string.a11y_planned, Formats.hourMinute(itinerary.scheduledEnd))
                        Text(
                            Formats.hourMinute(itinerary.scheduledEnd),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.texteSecondaire,
                            textDecoration = TextDecoration.LineThrough,
                            modifier = Modifier.padding(bottom = 2.dp).semantics { contentDescription = planned },
                        )
                    }
                }
                Box(contentAlignment = Alignment.CenterEnd) {
                    if (minutes != null) {
                        Text(
                            stringResource(R.string.departure_in_minutes, minutes),
                            style = countdownStyle(),
                            textAlign = TextAlign.End,
                        )
                    }
                }
            }
            TripStartLine(itinerary)
        }
        LegBadges(summaryLegs(itinerary))
        SideOrBelow(gap = 8.dp) {
            val day = Formats.dayOffset(itinerary.start, now)
            Text(
                if (day == 0) transfersText(itinerary.transfers)
                else stringResource(R.string.joined_with_dot, transfersText(itinerary.transfers), dayText(itinerary.start, now)),
                style = MaterialTheme.typography.bodyMedium,
                color = c.texteSecondaire,
            )
            ItineraryStatusLabel(status)
        }
        // Une seule étiquette par carte : la correspondance compromise l'emporte sur la courte.
        val tight = Connections.tight(itinerary.legs)
        val connectionLabel = when {
            tight.any { it.compromised } -> stringResource(R.string.connection_compromised)
            tight.isNotEmpty() -> stringResource(R.string.connection_short)
            else -> null
        }
        if (labels.isNotEmpty() || recommendedLabel != null || connectionLabel != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (recommendedLabel != null) FilledChip(recommendedLabel)
                labels.forEach { OutlineChip(it) }
                if (connectionLabel != null) OutlineChip(connectionLabel, icon = PadIcons.Warning)
            }
        }
    }
}

/** « depuis Ganges Mairie · 49 min » : l'arrêt de la première étape en transport, s'il y en a une, puis la durée. */
@Composable
private fun TripStartLine(itinerary: Itinerary) {
    val duration = durationText(itinerary.durationSeconds)
    val stop = itinerary.legs.firstOrNull { it.isTransit }?.fromName
    Text(
        if (stop == null) duration
        else stringResource(R.string.joined_with_dot, stringResource(R.string.results_from_stop, stop), duration),
        style = MaterialTheme.typography.bodyMedium,
        color = Kit.couleurs.texteSecondaire,
    )
}

/**
 * Deux éléments sur une ligne, le second dans la place qui reste à droite (comme un `Row` où il a `weight(1f)`).
 * Quand cette place ne loge même plus son mot le plus long (police agrandie), le second passe dessous,
 * sur toute la largeur, au lieu d'être écrasé lettre par lettre.
 */
@Composable
fun SideOrBelow(
    gap: Dp,
    modifier: Modifier = Modifier,
    /** Vrai : le second ne reste à droite que s'il y tient sur une seule ligne ; sinon il passe dessous. */
    keepWhole: Boolean = false,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier) { measurables, constraints ->
        require(measurables.size == 2) { "SideOrBelow attend deux éléments" }
        val (first, second) = measurables
        val width = constraints.maxWidth
        val firstPlaceable = first.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val left = width - firstPlaceable.width - gap.roundToPx()
        val needed = if (keepWhole) second.maxIntrinsicWidth(constraints.maxHeight) else second.minIntrinsicWidth(constraints.maxHeight)
        if (left > 0 && left >= needed) {
            val secondPlaceable = second.measure(Constraints(minWidth = left, maxWidth = left))
            val height = maxOf(firstPlaceable.height, secondPlaceable.height)
            layout(width, height) {
                firstPlaceable.place(0, (height - firstPlaceable.height) / 2)
                secondPlaceable.place(width - left, (height - secondPlaceable.height) / 2)
            }
        } else {
            val secondPlaceable = second.measure(Constraints(minWidth = width, maxWidth = width))
            layout(width, firstPlaceable.height + secondPlaceable.height) {
                firstPlaceable.place(0, 0)
                secondPlaceable.place(0, firstPlaceable.height)
            }
        }
    }
}

/**
 * Petite étiquette à bord fin : « Le plus rapide », « Voie 2 ». Le texte porte l'information, pas la couleur.
 * Coins de rayon fixe plutôt qu'en demi-cercle : à grande police, sur deux lignes, le texte garde sa marge.
 */
@Composable
fun OutlineChip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = Kit.couleurs
    Row(
        modifier
            .border(1.5.dp, c.texte, RoundedCornerShape(CHIP_RADIUS))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = c.texte, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.texte)
    }
}

/** Rayon des étiquettes : celui d'une étiquette d'une ligne à taille normale, qui reste ainsi en pastille. */
private val CHIP_RADIUS = 11.dp

/** Étiquette pleine du trajet conseillé : fond encre, texte clair et coche. */
@Composable
fun FilledChip(text: String, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    Row(
        modifier
            .clip(RoundedCornerShape(CHIP_RADIUS))
            .background(c.texte)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(PadIcons.Check, contentDescription = null, tint = c.fond, modifier = Modifier.size(14.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = c.fond)
    }
}

// ----- Encadré d'alerte

/** Encadré d'alerte en ton d'accent clair, avec un bouton à contour facultatif sous le texte. */
@Composable
fun AlertBox(text: String, modifier: Modifier = Modifier, actionText: String? = null, onAction: (() -> Unit)? = null) {
    val c = Kit.couleurs
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(c.accentDoux)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(PadIcons.Warning, contentDescription = null, tint = c.texte, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, color = c.texte, modifier = Modifier.weight(1f))
        }
        if (actionText != null && onAction != null) SecondaryButton(actionText, onClick = onAction)
    }
}

// ----- États : chargement, vide, erreur

/** Bandeau « Recherche en cours… », avec la mascotte qui marche, de la couleur du texte du bandeau. */
@Composable
fun LoadingBanner(message: String, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(c.texte)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        WalkingMascot(36.dp, tint = c.fond)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = c.fond)
    }
}

@Composable
fun EmptyState(
    text: String,
    modifier: Modifier = Modifier,
    /** Titre au-dessus de la phrase ; la phrase passe alors en plus petit. */
    title: String? = null,
    /** Ce qui suit la phrase : un conseil, un bouton. */
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Mascot(72.dp, tint = Kit.couleurs.texteSecondaire)
        if (title != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Kit.couleurs.texte,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Kit.couleurs.texteSecondaire,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Text(
                text,
                style = MaterialTheme.typography.bodyLarge,
                color = Kit.couleurs.texteSecondaire,
                textAlign = TextAlign.Center,
            )
        }
        content()
    }
}

/** Phrase qui dit la cause d'une erreur : pas de connexion, serveur injoignable, ou date hors des horaires. */
@Composable
fun errorText(cause: ErrorCause): String = stringResource(
    when (cause) {
        ErrorCause.OFFLINE -> R.string.error_offline
        ErrorCause.SERVER -> R.string.error_server
        ErrorCause.NO_TIMETABLE -> R.string.error_no_timetable
    },
)

/**
 * Message d'erreur sobre, sans humour, avec le bouton « Réessayer ».
 * Pour une date hors des horaires, réessayer ne changerait rien : [onEdit], s'il est donné, rouvre la recherche.
 */
@Composable
fun ErrorState(cause: ErrorCause, onRetry: () -> Unit, modifier: Modifier = Modifier, onEdit: (() -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            errorText(cause),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (cause == ErrorCause.NO_TIMETABLE && onEdit != null) {
            SecondaryButton(stringResource(R.string.results_edit), onClick = onEdit)
        } else {
            SecondaryButton(stringResource(R.string.action_retry), onClick = onRetry)
        }
    }
}

// ----- Boutons et filtres

/** Le bouton plein de l'écran : un seul par écran. Le texte posé dessus est toujours foncé. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = 56.dp,
    enabled: Boolean = true,
) {
    val c = Kit.couleurs
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = height),
        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.surAccent),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Action secondaire en ton clair. */
@Composable
fun TonalButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val c = Kit.couleurs
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = c.accentDoux, contentColor = c.texte),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Action secondaire en contour. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = 48.dp,
    enabled: Boolean = true,
) {
    val c = Kit.couleurs
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = height),
        border = BorderStroke(1.dp, c.texteAttenue),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.texte),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Lien en texte souligné d'accent. La zone tactile fait 48 de haut même si le texte est petit. */
@Composable
fun UnderlinedLink(text: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Kit.couleurs
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick, role = Role.Button)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.drawBehind {
                val y = size.height + 2.dp.toPx()
                drawLine(c.accent, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = c.texte, modifier = Modifier.size(14.dp))
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = c.texte)
        }
    }
}

/** Filtre avec coche quand il est sélectionné. */
@Composable
fun CheckChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = if (selected) {
            { Icon(PadIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = c.texteSecondaire,
            selectedContainerColor = c.accentDoux,
            selectedLabelColor = c.texte,
            selectedLeadingIconColor = c.texte,
        ),
        border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = c.texteAttenue),
        modifier = modifier.heightIn(min = 48.dp),
    )
}

/** Boutons segmentés : un seul choix actif, marqué d'une coche. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    SingleChoiceSegmentedButtonRow(modifier) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = c.accentDoux,
                    activeContentColor = c.texte,
                    activeBorderColor = c.texteAttenue,
                    inactiveContainerColor = c.fond,
                    inactiveContentColor = c.texte,
                    inactiveBorderColor = c.texteAttenue,
                ),
                icon = {
                    if (value == selected) Icon(PadIcons.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                // Pas de limite de lignes : à grande police, le libellé passe à la ligne plutôt que d'être coupé.
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Résultat de recherche d'un arrêt ou d'un lieu. */
@Composable
fun PlaceRow(
    place: Place,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Bouton placé en bout de ligne (l'étoile « Enregistrer ce lieu »). */
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = Kit.couleurs
    Column(modifier.fillMaxWidth().clickable(onClick = onClick, role = Role.Button)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                if (place.isStop) PadIcons.Clock else PadIcons.Pin,
                contentDescription = stringResource(if (place.isStop) R.string.place_stop else R.string.place_address),
                tint = c.texteSecondaire,
            )
            Column(Modifier.weight(1f)) {
                Text(place.name, style = MaterialTheme.typography.bodyLarge)
                if (!place.area.isNullOrBlank()) {
                    Text(place.area, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
                }
            }
            trailing?.invoke()
        }
        HorizontalDivider(color = c.separateur)
    }
}

/** Ligne à toucher avec une icône ronde, un titre et une précision : « Ma position », un lieu enregistré. */
@Composable
fun ShortcutRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Kit.couleurs
    Column(modifier.fillMaxWidth().clickable(onClick = onClick, role = Role.Button)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(c.carte), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = c.texte, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
                }
            }
        }
        HorizontalDivider(color = c.separateur)
    }
}

/** Adresse d'un lieu sur une ligne : « 12 rue des Lilas, Ganges ». */
fun placeAddress(place: Place): String = listOfNotNull(place.name, place.area?.takeIf { it.isNotBlank() }).joinToString(", ")

/** Fenêtre qui demande le nom à donner à un lieu (« Maison », « Chez Mamie »). */
@Composable
fun PlaceNameDialog(title: String, address: String, initialName: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val c = Kit.couleurs
    // Champ « à état » : c'est la forme de champ qui se laisse essayer dans une fenêtre sans téléphone.
    val state = rememberTextFieldState(initialName)
    val name = state.text.toString()
    val canSave = name.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.fond,
        titleContentColor = c.texte,
        textContentColor = c.texte,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(address, style = MaterialTheme.typography.bodyMedium, color = c.texteSecondaire)
                OutlinedTextField(
                    state = state,
                    label = { Text(stringResource(R.string.place_name_field)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = InputTransformation.maxLength(40),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.place_name_hint), style = MaterialTheme.typography.bodySmall, color = c.texteSecondaire)
            }
        },
        confirmButton = {
            TextButton(enabled = canSave, onClick = { onSave(name.trim()) }) {
                Text(stringResource(R.string.action_save), color = if (canSave) c.texte else c.texteSecondaire)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = c.texte) }
        },
    )
}
