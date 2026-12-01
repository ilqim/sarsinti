package com.ilkimeren.sarsinti.data.model

/** Konumum nasıl belirlendi. */
enum class LocationSource {
    /** Cihaz konumu (bir kez alınır). */
    GPS,

    /** İl/ilçe listesinden; koordinat il merkezidir. */
    LIST,

    /** Haritadan işaretlendi. */
    MAP,
}

/**
 * Kullanıcının "Konumum"u (bağlam 3.1). Yalnızca cihazda saklanır, sunucuya gönderilmez.
 * İl/ilçe Hissedilme (11) ve bildirim metinleri (07) için; mesafeler koordinattan hesaplanır.
 */
data class HomeLocation(
    val latitude: Double,
    val longitude: Double,
    val province: String?,
    val district: String?,
    val source: LocationSource,
)

/** Deprem bildirimi kuralı (bağlam 3.6). Varsayılan öneri: 100 km içinde M4 ve üzeri. */
data class NotificationRule(
    val minMagnitude: Double = DEFAULT_MIN_MAGNITUDE,
    val maxDistanceKm: Int = DEFAULT_MAX_DISTANCE_KM,
) {
    companion object {
        const val DEFAULT_MIN_MAGNITUDE = 4.0
        const val DEFAULT_MAX_DISTANCE_KM = 100
        val MAGNITUDE_OPTIONS = listOf(3.0, 4.0, 5.0)
        val DISTANCE_OPTIONS_KM = listOf(50, 100, 250, 500)
    }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Tüm kullanıcı ayarları (DataStore). */
data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val homeLocation: HomeLocation? = null,
    val notificationRule: NotificationRule = NotificationRule(),
    /** Bildirimlerde Konumum'a uzaklıktan bağımsız takip edilen iller (ör. ailenin ili). */
    val followedProvinces: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /**
     * Bu andan önceki depremler bildirilmez (epoch ms). İlk açılış tamamlanınca ve bildirimi
     * etkileyen bir ayar (kural, Konumum, takip edilen iller) değişince "şimdi" olur (07).
     */
    val alertsSinceMillis: Long = 0L,
    /** Hane bilgileri (08); `null`: henüz girilmedi (Çantam ilk açılışta formu gösterir). */
    val household: HouseholdInfo? = null,
    /** Çantanın en son kontrol edildiği an (09: "Kontrol ettim"; ilk değer hane bilgilerinin girildiği an). */
    val kitCheckedAtMillis: Long? = null,
    /** 6 aylık kontrol hatırlatmasının en son gönderildiği an. */
    val kitCheckReminderSentAtMillis: Long? = null,
    /** Görünen ad (10); Aile Çemberi'nde diğer üyelere gösterilir. `null`: belirlenmedi. */
    val displayName: String? = null,
    /** Sunum (demo) modu (11): detay sayfasında "Demo verisi üret" düğmesi görünür. */
    val demoMode: Boolean = false,
    /**
     * 18 (kullanıcı kararı): Aile Çemberi'nde değilken verilen "Yardım lazım". Yalnızca cihazda;
     * Ana Sayfa'da 112'li kırmızı kart "Artık güvendeyim" denene kadar kalır. `null`: açık istek yok.
     */
    val localHelpRequest: LocalHelpRequest? = null,
)

/** Çembersiz yardım isteği (18): hangi depreme, ne zaman. */
data class LocalHelpRequest(val eventId: String, val eventLabel: String?, val createdAtMillis: Long)

/** İl ve ilçeleri (`assets/provinces.json`, kaynak: turkiye-api, MIT). Koordinat il merkezidir. */
data class Province(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val districts: List<String>,
)
