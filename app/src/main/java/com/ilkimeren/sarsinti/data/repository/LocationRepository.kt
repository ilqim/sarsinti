package com.ilkimeren.sarsinti.data.repository

import com.ilkimeren.sarsinti.data.local.ProvinceAssets
import com.ilkimeren.sarsinti.data.location.DeviceLocationSource
import com.ilkimeren.sarsinti.data.model.Coordinates
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.LocationSource
import com.ilkimeren.sarsinti.data.model.Province
import com.ilkimeren.sarsinti.util.PlaceMatcher

/** GPS sonucu: konum ya da neden alınamadığı. */
sealed interface GpsResult {
    data class Success(val location: HomeLocation) : GpsResult
    data object NoPermission : GpsResult
    data object LocationOff : GpsResult
    data object Unavailable : GpsResult
}

/**
 * Konumum'u belirleme: cihaz konumu, il/ilçe listesi ya da haritadan seçilen nokta.
 * İl/ilçe adı Geocoder ile bulunur; bulunamazsa en yakın il merkezi kullanılır.
 */
interface LocationRepository {
    suspend fun provinces(): List<Province>
    suspend fun locateWithGps(): GpsResult
    suspend fun fromMap(latitude: Double, longitude: Double): HomeLocation

    /** Listeden seçim: koordinat il merkezidir (ilçe koordinatı veri setinde yok). */
    fun fromList(province: Province, district: String?): HomeLocation

    /** O anki konum (Aile Çemberi durumu, 12); izin yoksa, konum kapalıysa ya da alınamazsa `null`. */
    suspend fun currentCoordinates(): Coordinates?

    /** Konum alınamayınca nedenini göstermek için (12). */
    fun hasLocationPermission(): Boolean
    fun isLocationEnabled(): Boolean
}

class DefaultLocationRepository(
    private val device: DeviceLocationSource,
    private val provinceAssets: ProvinceAssets,
) : LocationRepository {

    override suspend fun provinces(): List<Province> = provinceAssets.provinces()

    override suspend fun locateWithGps(): GpsResult {
        if (!device.hasPermission()) return GpsResult.NoPermission
        if (!device.isLocationEnabled()) return GpsResult.LocationOff
        val location = device.currentLocation() ?: return GpsResult.Unavailable
        return GpsResult.Success(resolve(location.latitude, location.longitude, LocationSource.GPS))
    }

    override fun hasLocationPermission(): Boolean = device.hasPermission()

    override fun isLocationEnabled(): Boolean = device.isLocationEnabled()

    override suspend fun currentCoordinates(): Coordinates? {
        if (!device.hasPermission() || !device.isLocationEnabled()) return null
        return device.currentLocation()?.let { Coordinates(it.latitude, it.longitude) }
    }

    override suspend fun fromMap(latitude: Double, longitude: Double): HomeLocation =
        resolve(latitude, longitude, LocationSource.MAP)

    override fun fromList(province: Province, district: String?): HomeLocation = HomeLocation(
        latitude = province.latitude,
        longitude = province.longitude,
        province = province.name,
        district = district,
        source = LocationSource.LIST,
    )

    private suspend fun resolve(latitude: Double, longitude: Double, source: LocationSource): HomeLocation {
        val provinces = provinceAssets.provinces()
        val place = device.reverseGeocode(latitude, longitude)
        val province = PlaceMatcher.matchProvince(provinces, place?.province)
            ?: PlaceMatcher.nearestProvince(provinces, latitude, longitude)
        val district = province?.let { PlaceMatcher.matchDistrict(it, place?.district) }
        return HomeLocation(latitude, longitude, province?.name, district, source)
    }
}
