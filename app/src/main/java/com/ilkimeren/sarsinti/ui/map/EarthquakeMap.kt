package com.ilkimeren.sarsinti.ui.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ilkimeren.sarsinti.data.model.AssemblyArea
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.ui.theme.SarsintiTheme
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView

/** Haritanın konumu ve yakınlığı. Ekrandan çıkıp dönünce harita kaldığı yerden açılsın diye ViewModel'de tutulur. */
data class MapCamera(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double,
) {
    companion object {
        /** Türkiye'nin tamamı telefon ekranına sığacak şekilde. */
        val TURKEY = MapCamera(latitude = 39.0, longitude = 35.3, zoom = 5.6)
    }
}

/**
 * OpenStreetMap haritası (osmdroid) + deprem katmanı. Harita ekranında ve detay sayfasındaki küçük
 * haritada kullanılır.
 *
 * @param interactive `false` ise harita kaydırılamaz/yakınlaştırılamaz (detaydaki küçük harita).
 * @param onCameraChanged Kullanıcı haritayı kaydırdıkça/yakınlaştırdıkça son konum.
 * @param onEarthquakeTap Dokunulan deprem, boş yere dokunulursa `null`. Verilmezse dokunma yok sayılır.
 */
@Composable
fun EarthquakeMap(
    earthquakes: List<Earthquake>,
    selectedEventId: String?,
    initialCamera: MapCamera,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    onCameraChanged: ((MapCamera) -> Unit)? = null,
    onEarthquakeTap: ((Earthquake?) -> Unit)? = null,
    homeLocation: HomeLocation? = null,
    assemblyAreas: List<AssemblyArea> = emptyList(),
) {
    // Android Studio önizlemesinde osmdroid çalışmaz; yerine düz bir alan çizilir.
    if (LocalInspectionMode.current) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }

    val mapView = rememberMapView(initialCamera = initialCamera, interactive = interactive)

    val density = LocalDensity.current.density
    val magnitudeColors = SarsintiTheme.magnitudeColors
    val outlineColor = MaterialTheme.colorScheme.surface.toArgb()
    val currentOnTap by rememberUpdatedState(onEarthquakeTap)
    val tapEnabled = onEarthquakeTap != null

    // Tema değişince (açık/koyu) katman yeni renklerle yeniden kurulur.
    val overlay = remember(magnitudeColors, outlineColor, density, tapEnabled) {
        EarthquakeOverlay(
            density = density,
            fillColorFor = { magnitude -> magnitudeColors.forMagnitude(magnitude).container.toArgb() },
            outlineColor = outlineColor,
            onTap = if (tapEnabled) { earthquake -> currentOnTap?.invoke(earthquake) } else null,
        )
    }
    DisposableEffect(mapView, overlay) {
        mapView.overlays.add(overlay)
        onDispose { mapView.overlays.remove(overlay) }
    }

    // Toplanma alanları (15) depremlerin üstünde, Konumum'un altında çizilir.
    val assemblyFill = AssemblyAreaColor.toArgb()
    val assemblyOverlay = remember(assemblyFill, outlineColor, density) {
        AssemblyAreaOverlay(density = density, fillColor = assemblyFill, outlineColor = outlineColor)
    }
    DisposableEffect(mapView, assemblyOverlay) {
        mapView.overlays.add(assemblyOverlay)
        onDispose { mapView.overlays.remove(assemblyOverlay) }
    }

    // Konumum işareti depremlerin üstünde çizilir.
    val homeFill = MaterialTheme.colorScheme.primary.toArgb()
    val homeOverlay = remember(homeFill, outlineColor, density) {
        HomeMarkerOverlay(density = density, fillColor = homeFill, outlineColor = outlineColor)
    }
    DisposableEffect(mapView, homeOverlay) {
        mapView.overlays.add(homeOverlay)
        onDispose { mapView.overlays.remove(homeOverlay) }
    }

    val currentOnCameraChanged by rememberUpdatedState(onCameraChanged)
    DisposableEffect(mapView) {
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean = reportCamera()
            override fun onZoom(event: ZoomEvent?): Boolean = reportCamera()

            private fun reportCamera(): Boolean {
                val center = mapView.mapCenter
                currentOnCameraChanged?.invoke(MapCamera(center.latitude, center.longitude, mapView.zoomLevelDouble))
                return false
            }
        }
        mapView.addMapListener(listener)
        onDispose { mapView.removeMapListener(listener) }
    }

    AndroidView(
        factory = { mapView },
        // osmdroid MapView kendi sınırlarının dışına da çizer; kırpılmazsa üstündeki/altındaki
        // içeriği örter (12.5b harita, 17 detay kartı).
        modifier = modifier.clipToBounds(),
        update = { view ->
            overlay.setData(earthquakes, selectedEventId)
            assemblyOverlay.setAreas(assemblyAreas)
            homeOverlay.setHome(homeLocation?.latitude, homeLocation?.longitude)
            view.invalidate()
        },
    )
}

/** Ekranın yaşam döngüsüne bağlı bir `MapView`: arka plana geçince durur, ekrandan çıkınca kapanır. */
@Composable
private fun rememberMapView(initialCamera: MapCamera, interactive: Boolean): MapView {
    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            isTilesScaledToDpi = true
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = MIN_ZOOM
            maxZoomLevel = MAX_ZOOM
            setMultiTouchControls(interactive)
            isFlingEnabled = interactive
            isHorizontalMapRepetitionEnabled = false
            controller.setZoom(initialCamera.zoom)
            controller.setCenter(GeoPoint(initialCamera.latitude, initialCamera.longitude))
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }
    return mapView
}

/** Toplanma alanı işareti: deprem renklerinden (yeşil-sarı-turuncu-kırmızı) ayrışan camgöbeği. */
val AssemblyAreaColor = Color(0xFF00838F)

private const val MIN_ZOOM = 4.0
private const val MAX_ZOOM = 18.0
