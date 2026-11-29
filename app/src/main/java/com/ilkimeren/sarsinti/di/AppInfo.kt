package com.ilkimeren.sarsinti.di

import com.ilkimeren.sarsinti.BuildConfig

/** Uygulamanın dış servislere kendini tanıttığı bilgiler. */
object AppInfo {

    /**
     * Tüm isteklerde (AFAD, OSM harita kareleri, Overpass, ileride Worker) aynı User-Agent.
     * OSM kare kullanım politikası uygulamaya özel bir User-Agent ister; osmdroid'in varsayılanı engellenir.
     */
    val USER_AGENT: String = "Sarsinti/${BuildConfig.VERSION_NAME} (Android; github.com/ilqim/sarsinti)"

    /** Overpass isteklerinde Referer olarak gönderilir (15b). */
    const val WEBSITE: String = "https://github.com/ilqim/sarsinti"
}
