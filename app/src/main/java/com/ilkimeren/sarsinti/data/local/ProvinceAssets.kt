package com.ilkimeren.sarsinti.data.local

import android.content.Context
import com.ilkimeren.sarsinti.data.model.Province
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * 81 il, il merkezi koordinatları ve 973 ilçe (`assets/provinces.json`).
 *
 * Kaynak: turkiye-api (github.com/ubeydeozdmr/turkiye-api, MIT lisansı, 2025 ilçe verisi).
 * Oturum 06'da sadeleştirilerek (ad, koordinat, ilçe adları) varlık dosyasına dönüştürüldü.
 * Türkçe alfabe sırasıyla kaydedildi. İlk istekte okunur, sonra bellekte tutulur.
 */
class ProvinceAssets(context: Context) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private var cache: List<Province>? = null

    suspend fun provinces(): List<Province> = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            val text = appContext.assets.open(FILE_NAME).bufferedReader().use { it.readText() }
            parse(text)
        }.also { cache = it }
    }

    @Serializable
    private data class ProvinceDto(
        val name: String,
        val lat: Double,
        val lon: Double,
        val districts: List<String> = emptyList(),
    )

    companion object {
        private const val FILE_NAME = "provinces.json"
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): List<Province> =
            json.decodeFromString<List<ProvinceDto>>(text).map {
                Province(name = it.name, latitude = it.lat, longitude = it.lon, districts = it.districts)
            }
    }
}
