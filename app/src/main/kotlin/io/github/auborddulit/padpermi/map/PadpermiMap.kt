// Padpermi — itinéraires sans voiture
// Copyright (C) 2026 auborddulit
// SPDX-License-Identifier: AGPL-3.0-or-later

package io.github.auborddulit.padpermi.map

import android.animation.ValueAnimator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.auborddulit.padpermi.R
import io.github.auborddulit.padpermi.model.GeoPoint
import io.github.auborddulit.padpermi.ui.theme.Pad
import io.github.auborddulit.padpermi.ui.theme.PadpermiColors
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** Aspect d'un tronçon : pointillé (marche, vélo), trait moyen (réseau urbain), trait fort (car, train). */
enum class LineStyle { DOTTED, URBAN, MAIN }

/** LINE : numéro de ligne écrit sur le tracé, sans point. */
enum class MarkerKind { ENDPOINT, TRANSFER, STOP, STOP_SELECTED, USER, LINE }

data class MapLine(val points: List<GeoPoint>, val style: LineStyle)

data class MapMarker(val id: String, val position: GeoPoint, val kind: MarkerKind, val label: String? = null)

private const val SOURCE_LINES = "padpermi-lines"
private const val SOURCE_MARKERS = "padpermi-markers"
private const val LAYER_STOPS = "padpermi-stops"
private const val LAYER_STOPS_SELECTED = "padpermi-stops-selected"

/**
 * Carte MapLibre sur fond OpenStreetMap. Les couleurs viennent du thème.
 * [fitTo] : points à garder visibles au premier affichage.
 * [focus] : quand il change, la carte glisse pour montrer ces points ; nul, elle revient à [fitTo].
 * [refit] : chaque fois que ce nombre change, la carte revient à [focus] ou, à défaut, à [fitTo].
 * [onMovedByUser] : appelé quand l'utilisateur déplace ou zoome la carte du doigt.
 */
@Composable
fun PadpermiMap(
    lines: List<MapLine>,
    markers: List<MapMarker>,
    fitTo: List<GeoPoint>,
    description: String,
    modifier: Modifier = Modifier,
    onMarkerClick: ((String) -> Unit)? = null,
    focus: List<GeoPoint>? = null,
    refit: Int = 0,
    onMovedByUser: (() -> Unit)? = null,
) {
    val colors = Pad.colors
    // La carte est recréée quand le thème change, pour charger le fond clair ou sombre.
    key(colors.isDark, colors.accent) {
        MapHost(lines, markers, fitTo, description, colors, modifier, onMarkerClick, focus, refit, onMovedByUser)
    }
}

@Composable
private fun MapHost(
    lines: List<MapLine>,
    markers: List<MapMarker>,
    fitTo: List<GeoPoint>,
    description: String,
    colors: PadpermiColors,
    modifier: Modifier,
    onMarkerClick: ((String) -> Unit)?,
    focus: List<GeoPoint>?,
    refit: Int,
    onMovedByUser: (() -> Unit)?,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val paddingPx = with(LocalDensity.current) { 56.dpToPx() }
    val currentClick by rememberUpdatedState(onMarkerClick)
    var style by remember { mutableStateOf<Style?>(null) }
    var readyMap by remember { mutableStateOf<MapLibreMap?>(null) }
    // Le fond de carte (style et tuiles d'OpenFreeMap) n'a pas pu venir : on le dit sur la carte.
    var styleFailed by remember { mutableStateOf(false) }
    // Le premier cadrage est fait à la création ; on ne bouge ensuite que si [focus] change.
    var lastFocus by remember { mutableStateOf(focus) }
    var lastRefit by remember { mutableStateOf(refit) }
    val currentMoved by rememberUpdatedState(onMovedByUser)

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply {
            onCreate(null)
            addOnDidFailLoadingMapListener { styleFailed = true }
            addOnDidFinishLoadingStyleListener { styleFailed = false }
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapView) {
        mapView.getMapAsync { map ->
            map.uiSettings.isRotateGesturesEnabled = false
            map.uiSettings.isTiltGesturesEnabled = false
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isAttributionEnabled = true
            fitCamera(map, focus ?: fitTo, paddingPx)
            readyMap = map
            map.setStyle(Style.Builder().fromUri(if (colors.isDark) MapConfig.STYLE_DARK else MapConfig.STYLE_LIGHT)) { loaded ->
                addLayers(loaded, colors)
                style = loaded
            }
            map.addOnCameraMoveStartedListener { reason ->
                if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) currentMoved?.invoke()
            }
            map.addOnMapClickListener { point ->
                val click = currentClick ?: return@addOnMapClickListener false
                val screen = map.projection.toScreenLocation(point)
                val touch = android.graphics.RectF(
                    screen.x - paddingPx / 2, screen.y - paddingPx / 2,
                    screen.x + paddingPx / 2, screen.y + paddingPx / 2,
                )
                val hit = map.queryRenderedFeatures(touch, LAYER_STOPS, LAYER_STOPS_SELECTED).firstOrNull()
                val id = hit?.getStringProperty("id")
                if (id != null) {
                    click(id)
                    true
                } else {
                    false
                }
            }
        }
    }

    LaunchedEffect(style, lines, markers) {
        val loaded = style ?: return@LaunchedEffect
        if (!loaded.isFullyLoaded) return@LaunchedEffect
        loaded.getSourceAs<GeoJsonSource>(SOURCE_LINES)?.setGeoJson(lineFeatures(lines))
        loaded.getSourceAs<GeoJsonSource>(SOURCE_MARKERS)?.setGeoJson(markerFeatures(markers))
    }

    LaunchedEffect(readyMap, focus) {
        val map = readyMap ?: return@LaunchedEffect
        if (focus == lastFocus) return@LaunchedEffect
        lastFocus = focus
        fitCamera(map, focus ?: fitTo, paddingPx, animated = true)
    }

    LaunchedEffect(readyMap, refit) {
        val map = readyMap ?: return@LaunchedEffect
        if (refit == lastRefit) return@LaunchedEffect
        lastRefit = refit
        fitCamera(map, focus ?: fitTo, paddingPx, animated = true)
    }

    Box(modifier) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize().semantics { contentDescription = description })
        if (styleFailed) {
            Text(
                stringResource(R.string.map_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.outline, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/**
 * Le déplacement de la carte n'est animé que si le téléphone garde ses animations :
 * réglé pour les supprimer (accessibilité, options pour les développeurs), la carte saute directement.
 */
internal fun cameraAnimated(requested: Boolean): Boolean = requested && ValueAnimator.areAnimatorsEnabled()

private fun Int.dpToPx(): Float = this * android.content.res.Resources.getSystem().displayMetrics.density

private fun fitCamera(map: MapLibreMap, points: List<GeoPoint>, paddingPx: Float, animated: Boolean = false) {
    val distinct = points.distinct()
    val update = when {
        distinct.isEmpty() -> return
        distinct.size == 1 -> CameraUpdateFactory.newLatLngZoom(LatLng(distinct[0].lat, distinct[0].lon), 15.0)
        else -> CameraUpdateFactory.newLatLngBounds(
            LatLngBounds.Builder().includes(distinct.map { LatLng(it.lat, it.lon) }).build(), paddingPx.toInt(),
        )
    }
    if (cameraAnimated(animated)) map.animateCamera(update, 600) else map.moveCamera(update)
}

private fun lineFeatures(lines: List<MapLine>): FeatureCollection = FeatureCollection.fromFeatures(
    lines.filter { it.points.size >= 2 }.map { line ->
        Feature.fromGeometry(LineString.fromLngLats(line.points.map { Point.fromLngLat(it.lon, it.lat) })).apply {
            addStringProperty("style", line.style.name)
        }
    },
)

private fun markerFeatures(markers: List<MapMarker>): FeatureCollection = FeatureCollection.fromFeatures(
    markers.map { marker ->
        Feature.fromGeometry(Point.fromLngLat(marker.position.lon, marker.position.lat)).apply {
            addStringProperty("id", marker.id)
            addStringProperty("kind", marker.kind.name)
            addStringProperty("label", marker.label.orEmpty())
        }
    },
)

private fun kindIs(kind: MarkerKind): Expression = Expression.eq(Expression.get("kind"), Expression.literal(kind.name))

private fun styleIs(style: LineStyle): Expression = Expression.eq(Expression.get("style"), Expression.literal(style.name))

private fun addLayers(style: Style, c: PadpermiColors) {
    val on = c.onSurface.toArgb()
    val surface = c.surface.toArgb()
    val outline = c.outline.toArgb()
    val accent = c.accent.toArgb()

    style.addSource(GeoJsonSource(SOURCE_LINES, FeatureCollection.fromFeatures(emptyList<Feature>())))
    style.addSource(GeoJsonSource(SOURCE_MARKERS, FeatureCollection.fromFeatures(emptyList<Feature>())))

    style.addLayer(
        LineLayer("padpermi-line-dotted", SOURCE_LINES).withProperties(
            PropertyFactory.lineColor(outline),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineDasharray(arrayOf(0.2f, 2f)),
        ).withFilter(styleIs(LineStyle.DOTTED)),
    )
    style.addLayer(
        LineLayer("padpermi-line-urban", SOURCE_LINES).withProperties(
            PropertyFactory.lineColor(outline),
            PropertyFactory.lineWidth(6f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ).withFilter(styleIs(LineStyle.URBAN)),
    )
    style.addLayer(
        LineLayer("padpermi-line-main", SOURCE_LINES).withProperties(
            PropertyFactory.lineColor(on),
            PropertyFactory.lineWidth(7f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
        ).withFilter(styleIs(LineStyle.MAIN)),
    )

    // Position de l'utilisateur : halo d'accent et point cerclé.
    style.addLayer(
        CircleLayer("padpermi-user-halo", SOURCE_MARKERS).withProperties(
            PropertyFactory.circleRadius(26f),
            PropertyFactory.circleColor(accent),
            PropertyFactory.circleOpacity(0.3f),
        ).withFilter(kindIs(MarkerKind.USER)),
    )
    style.addLayer(
        CircleLayer("padpermi-user", SOURCE_MARKERS).withProperties(
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleColor(accent),
            PropertyFactory.circleStrokeColor(on),
            PropertyFactory.circleStrokeWidth(3f),
        ).withFilter(kindIs(MarkerKind.USER)),
    )

    fun dot(id: String, kind: MarkerKind, radius: Float, fill: Int, stroke: Float) = style.addLayer(
        CircleLayer(id, SOURCE_MARKERS).withProperties(
            PropertyFactory.circleRadius(radius),
            PropertyFactory.circleColor(fill),
            PropertyFactory.circleStrokeColor(on),
            PropertyFactory.circleStrokeWidth(stroke),
        ).withFilter(kindIs(kind)),
    )
    dot("padpermi-transfer", MarkerKind.TRANSFER, 6f, surface, 3f)
    dot("padpermi-endpoint", MarkerKind.ENDPOINT, 8f, accent, 3f)
    dot(LAYER_STOPS, MarkerKind.STOP, 14f, surface, 2f)
    dot(LAYER_STOPS_SELECTED, MarkerKind.STOP_SELECTED, 18f, accent, 2f)
    style.addLayer(
        CircleLayer("padpermi-stops-center", SOURCE_MARKERS).withProperties(
            PropertyFactory.circleRadius(4f),
            PropertyFactory.circleColor(on),
        ).withFilter(Expression.any(kindIs(MarkerKind.STOP), kindIs(MarkerKind.STOP_SELECTED))),
    )

    style.addLayer(
        SymbolLayer("padpermi-labels", SOURCE_MARKERS).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textFont(arrayOf(MapConfig.LABEL_FONT)),
            PropertyFactory.textSize(13f),
            PropertyFactory.textColor(on),
            PropertyFactory.textHaloColor(surface),
            PropertyFactory.textHaloWidth(2f),
            PropertyFactory.textAnchor(Property.TEXT_ANCHOR_TOP),
            PropertyFactory.textOffset(arrayOf(0f, 0.9f)),
            PropertyFactory.textOptional(true),
        ).withFilter(Expression.any(kindIs(MarkerKind.ENDPOINT), kindIs(MarkerKind.TRANSFER))),
    )

    // Numéro de ligne posé sur son tronçon : texte clair cerné de sombre, comme une pastille.
    style.addLayer(
        SymbolLayer("padpermi-line-labels", SOURCE_MARKERS).withProperties(
            PropertyFactory.textField(Expression.get("label")),
            PropertyFactory.textFont(arrayOf(MapConfig.LABEL_FONT_BOLD)),
            PropertyFactory.textSize(14f),
            PropertyFactory.textColor(surface),
            PropertyFactory.textHaloColor(on),
            PropertyFactory.textHaloWidth(3f),
            PropertyFactory.textAllowOverlap(true),
            PropertyFactory.textIgnorePlacement(true),
        ).withFilter(kindIs(MarkerKind.LINE)),
    )
}

