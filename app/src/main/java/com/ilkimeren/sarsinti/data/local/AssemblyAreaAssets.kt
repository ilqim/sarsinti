package com.ilkimeren.sarsinti.data.local

import android.content.Context
import com.ilkimeren.sarsinti.data.model.AssemblyArea
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Uygulamayla gelen toplanma alanları (`assets/assembly_areas.json`, 15).
 *
 * OpenStreetMap'teki `emergency=assembly_point` kayıtlarının Türkiye'deki tamamı (overpass-turbo'dan
 * dışa aktarılıp `tools/convert_assembly_areas.py` ile dönüştürüldü). İnternet yokken de (deprem anı)
 * arama yapılabilsin, Overpass sunucusu yanıt vermese de liste boş kalmasın diye. © OpenStreetMap
 * katkıda bulunanlar, ODbL. İlk istekte okunur, sonra bellekte tutulur.
 */
class AssemblyAreaAssets(context: Context) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private var cache: List<AssemblyArea>? = null

    suspend fun areas(): List<AssemblyArea> = mutex.withLock {
        cache ?: withContext(Dispatchers.IO) {
            val text = appContext.assets.open(FILE_NAME).bufferedReader().use { it.readText() }
            parse(text)
        }.also { cache = it }
    }

    @Serializable
    private data class FileDto(val timestamp: String? = null, val areas: List<AreaDto>)

    /** Kısa alan adları dosya boyutu için: k = OSM anahtarı, n = ad, a = enlem, o = boylam. */
    @Serializable
    private data class AreaDto(val k: String, val n: String? = null, val a: Double, val o: Double)

    companion object {
        private const val FILE_NAME = "assembly_areas.json"
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): List<AssemblyArea> =
            json.decodeFromString<FileDto>(text).areas.map { AssemblyArea(it.k, it.n, it.a, it.o) }
    }
}
