package com.ilkimeren.sarsinti.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** Geocoder'ın döndürdüğü ham il/ilçe adları (cihaz diline göre değişebilir). */
data class GeocodedPlace(val province: String?, val district: String?)

/**
 * Cihaz konumu, **yalnızca ön planda ve tek seferlik** (bağlam 3.1; arka plan izni yok).
 *
 * Oturum 06 kararı: Fused Location (Play Services) yerine Android'in `LocationManager`'ı kullanılır;
 * ek bağımlılık yok, Play Services olmayan cihazda/emülatörde de çalışır. İzin kontrolü çağıranda
 * (ekran) yapılır; izin yoksa `null` döner.
 */
class DeviceLocationSource(context: Context) {

    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Konum servisi (GPS ya da ağ) açık mı? */
    fun isLocationEnabled(): Boolean =
        locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
            locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true

    /**
     * Şu anki konum. 18: açık sağlayıcıların hepsinden (birleşik, ağ, GPS) aynı anda istenir ve ilk
     * gelen alınır; bina içinde GPS geç kalınca ağ konumu saniyeler içinde gelir. [TIMEOUT_MILLIS]
     * içinde alınamazsa yalnızca **en çok [MAX_LAST_KNOWN_AGE_MILLIS] önceki** son bilinen konum
     * kullanılır (önceden saatler öncesinin konumu da "anlık" diye paylaşılabiliyordu); yoksa `null`.
     */
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): Location? {
        val manager = locationManager ?: return null
        if (!hasPermission()) return null
        val enabled = manager.getProviders(true)
        val providers = PREFERRED_PROVIDERS.filter { it in enabled }
        if (providers.isEmpty()) return null
        val fresh = withTimeoutOrNull(TIMEOUT_MILLIS) {
            channelFlow {
                providers.forEach { provider ->
                    launch { runCatching { requestSingle(manager, provider) }.getOrNull()?.let { send(it) } }
                }
            }.firstOrNull()
        }
        if (fresh != null) return fresh
        val now = SystemClock.elapsedRealtimeNanos()
        return providers
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .filter { (now - it.elapsedRealtimeNanos) / 1_000_000 <= MAX_LAST_KNOWN_AGE_MILLIS }
            .maxByOrNull { it.elapsedRealtimeNanos }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingle(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { continuation ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val cancellation = android.os.CancellationSignal()
                continuation.invokeOnCancellation { cancellation.cancel() }
                manager.getCurrentLocation(provider, cancellation, appContext.mainExecutor) { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
            } else {
                // API 26-29'da arayüzün varsayılan gövdeleri yok; hepsi açıkça yazılır.
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        manager.removeUpdates(this)
                        if (continuation.isActive) continuation.resume(location)
                    }

                    @Deprecated("API 29'da kaldırıldı")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit
                }
                continuation.invokeOnCancellation { manager.removeUpdates(listener) }
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            }
        }

    /** Koordinatın il/ilçe adları; Geocoder yoksa ya da internet yoksa `null`. */
    suspend fun reverseGeocode(latitude: Double, longitude: Double): GeocodedPlace? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(appContext, Locale.forLanguageTag("tr"))
        val address: Address? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(TIMEOUT_MILLIS) {
                    suspendCancellableCoroutine { continuation ->
                        geocoder.getFromLocation(
                            latitude,
                            longitude,
                            1,
                            object : Geocoder.GeocodeListener {
                                override fun onGeocode(addresses: MutableList<Address>) {
                                    if (continuation.isActive) continuation.resume(addresses.firstOrNull())
                                }

                                override fun onError(errorMessage: String?) {
                                    if (continuation.isActive) continuation.resume(null)
                                }
                            },
                        )
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }
            }
        } catch (e: java.io.IOException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
        return address?.let { GeocodedPlace(province = it.adminArea, district = it.subAdminArea ?: it.locality) }
    }

    private companion object {
        const val TIMEOUT_MILLIS = 15_000L
        const val MAX_LAST_KNOWN_AGE_MILLIS = 2 * 60_000L

        /** Birleşik sağlayıcı (API 31+) Wi-Fi/baz istasyonu ve GPS'i kendisi birleştirir; en hızlısı. */
        val PREFERRED_PROVIDERS: List<String> = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }
    }
}
