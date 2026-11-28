package com.ilkimeren.sarsinti.ui.map

import android.content.Context
import org.osmdroid.config.Configuration
import java.io.File

/**
 * osmdroid'in uygulama genelindeki ayarları. İlk `MapView` oluşturulmadan önce,
 * `SarsintiApplication.onCreate` içinde bir kez çağrılır.
 */
object OsmdroidSetup {

    private const val PREFS_NAME = "osmdroid"
    private const val CACHE_MAX_BYTES = 100L * 1024 * 1024
    private const val CACHE_TRIM_BYTES = 80L * 1024 * 1024

    fun configure(context: Context, userAgent: String) {
        val appContext = context.applicationContext
        val basePath = File(appContext.cacheDir, "osmdroid")
        Configuration.getInstance().apply {
            load(appContext, appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))
            // OSM kare kullanım politikası: uygulamaya özel User-Agent zorunlu.
            userAgentValue = userAgent
            // Kareler uygulamanın önbellek klasöründe; depolama izni gerekmez, sistem gerekirse siler.
            osmdroidBasePath = basePath
            osmdroidTileCache = File(basePath, "tiles")
            tileFileSystemCacheMaxBytes = CACHE_MAX_BYTES
            tileFileSystemCacheTrimBytes = CACHE_TRIM_BYTES
        }
    }
}
