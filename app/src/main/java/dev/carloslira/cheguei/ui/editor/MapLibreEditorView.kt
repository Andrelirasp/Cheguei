package dev.carloslira.cheguei.ui.editor

import android.annotation.SuppressLint
import android.view.MotionEvent
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.ui.theme.CalmCyanPrimary
import dev.carloslira.cheguei.ui.theme.NightBackground
import dev.carloslira.cheguei.ui.theme.NightOutline
import dev.carloslira.cheguei.ui.theme.NightSurfaceElevated
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

private const val OPENFREEMAP_DARK_STYLE_URL = "https://tiles.openfreemap.org/styles/dark"
private const val RADIUS_SOURCE_ID = "radius-source"
private const val RADIUS_FILL_LAYER_ID = "radius-fill"
private const val RADIUS_OUTLINE_LAYER_ID = "radius-outline"
private const val PIN_SOURCE_ID = "pin-source"
private const val PIN_DOT_LAYER_ID = "pin-dot"

@SuppressLint("ClickableViewAccessibility")
@Composable
fun MapLibreEditorView(
    latitude: Double,
    longitude: Double,
    radiusMeters: Int,
    hasLocationPermission: Boolean,
    onMapTap: (Double, Double) -> Unit,
    onCenterOnUserClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnMapTap by rememberUpdatedState(onMapTap)
    val latestLatitude by rememberUpdatedState(latitude)
    val latestLongitude by rememberUpdatedState(longitude)
    val latestRadiusMeters by rememberUpdatedState(radiusMeters)

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var activeStyle by remember { mutableStateOf<Style?>(null) }
    var lastAnimatedLatLng by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var isDisposed by remember { mutableStateOf(false) }

    val mapView = remember {
        val options = MapLibreMapOptions.createFromAttributes(context)
            .textureMode(true)
        MapView(context, options).apply {
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN,
                    MotionEvent.ACTION_MOVE,
                    -> view.parent?.requestDisallowInterceptTouchEvent(true)

                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL,
                    -> view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> {
                    if (!isDisposed) {
                        isDisposed = true
                        mapView.onDestroy()
                    }
                }
                Lifecycle.Event.ON_ANY -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        mapView.getMapAsync { map ->
            if (isDisposed) return@getMapAsync
            mapLibreMap = map
            map.uiSettings.isAttributionEnabled = false
            map.uiSettings.isLogoEnabled = false

            val initialLat = latestLatitude
            val initialLng = latestLongitude
            val initialRadius = latestRadiusMeters
            lastAnimatedLatLng = initialLat to initialLng

            map.moveCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(initialLat, initialLng),
                    zoomForRadius(initialRadius),
                ),
            )

            map.addOnMapClickListener { point ->
                latestOnMapTap(point.latitude, point.longitude)
                true
            }

            val cyanArgb = CalmCyanPrimary.toArgb()
            val pinStrokeArgb = NightBackground.toArgb()
            val initialPolygon = createCirclePolygon(initialLat, initialLng, initialRadius)
            val initialPin = Point.fromLngLat(initialLng, initialLat)

            val styleBuilder = Style.Builder()
                .fromUri(OPENFREEMAP_DARK_STYLE_URL)
                .withSource(GeoJsonSource(RADIUS_SOURCE_ID, Feature.fromGeometry(initialPolygon)))
                .withLayer(
                    FillLayer(RADIUS_FILL_LAYER_ID, RADIUS_SOURCE_ID).withProperties(
                        PropertyFactory.fillColor(cyanArgb),
                        PropertyFactory.fillOpacity(0.18f),
                    ),
                )
                .withLayer(
                    LineLayer(RADIUS_OUTLINE_LAYER_ID, RADIUS_SOURCE_ID).withProperties(
                        PropertyFactory.lineColor(cyanArgb),
                        PropertyFactory.lineOpacity(0.85f),
                        PropertyFactory.lineWidth(2.5f),
                    ),
                )
                .withSource(GeoJsonSource(PIN_SOURCE_ID, Feature.fromGeometry(initialPin)))
                .withLayer(
                    CircleLayer(PIN_DOT_LAYER_ID, PIN_SOURCE_ID).withProperties(
                        PropertyFactory.circleRadius(7f),
                        PropertyFactory.circleColor(cyanArgb),
                        PropertyFactory.circleStrokeWidth(2.5f),
                        PropertyFactory.circleStrokeColor(pinStrokeArgb),
                    ),
                )

            map.setStyle(styleBuilder) { loadedStyle ->
                if (isDisposed) return@setStyle
                activeStyle = loadedStyle
            }
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!isDisposed) {
                isDisposed = true
                mapView.onPause()
                mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    LaunchedEffect(latitude, longitude, radiusMeters, activeStyle, mapLibreMap) {
        val style = activeStyle
        if (style != null && style.isFullyLoaded) {
            val polygon = createCirclePolygon(latitude, longitude, radiusMeters)
            style.getSourceAs<GeoJsonSource>(RADIUS_SOURCE_ID)?.setGeoJson(polygon)
            style.getSourceAs<GeoJsonSource>(PIN_SOURCE_ID)
                ?.setGeoJson(Point.fromLngLat(longitude, latitude))
        }

        val map = mapLibreMap
        val currentTarget = latitude to longitude
        if (map != null && lastAnimatedLatLng != currentTarget) {
            lastAnimatedLatLng = currentTarget
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(latitude, longitude),
                    zoomForRadius(radiusMeters),
                ),
            )
        }
    }

    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp)
            .clip(shape)
            .border(width = 1.dp, color = NightOutline, shape = shape),
    ) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
        )

        if (hasLocationPermission) {
            FilledTonalIconButton(
                onClick = onCenterOnUserClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(48.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = NightSurfaceElevated.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = "Centralizar na minha localização",
                )
            }
        }
    }
}

private fun createCirclePolygon(
    centerLat: Double,
    centerLng: Double,
    radiusMeters: Int,
): Polygon {
    val points = GeoUtils.createCircleCoordinates(centerLat, centerLng, radiusMeters)
        .map { (lng, lat) -> Point.fromLngLat(lng, lat) }
    return Polygon.fromLngLats(listOf(points))
}

private fun zoomForRadius(radiusMeters: Int): Double = when {
    radiusMeters <= 400 -> 15.2
    radiusMeters <= 800 -> 14.5
    radiusMeters <= 1500 -> 13.6
    radiusMeters <= 3000 -> 12.6
    else -> 11.8
}
