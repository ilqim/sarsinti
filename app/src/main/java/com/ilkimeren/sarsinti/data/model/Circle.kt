package com.ilkimeren.sarsinti.data.model

/**
 * Bir depreme verilen yanıt (bağlam 3.8, 12c/12d). Serbest durum yoktur; her yanıt bir depreme
 * aittir ve her deprem için ayrı tutulur (sonraki yanıt öncekini silmez).
 */
enum class CircleStatus {
    /** Hissetti, güvende (puanıyla). */
    SAFE,

    /** Hissetti, yardım lazım. Kişi "Artık güvendeyim" diyene kadar açık kalır. */
    HELP,

    /** Hissetmedi. */
    NOT_FELT,

    /** Yardım istemişti, artık güvende (12d). */
    RESOLVED,
}

/** Enlem/boylam (yanıt anındaki konum). */
data class Coordinates(val latitude: Double, val longitude: Double)

/** `circles/{circleId}` (bağlam 4.5). Bir kişi aynı anda tek çemberde olur (12 kararı). */
data class Circle(
    val id: String,
    val name: String,
    val ownerUid: String,
    val inviteCode: String,
    val memberUids: List<String>,
) {
    companion object {
        /** Çemberdeki en fazla kişi (Firestore kuralıyla aynı). */
        const val MAX_MEMBERS = 10
        const val NAME_MAX_LENGTH = 40
    }
}

/** Çember üyesi (`circles/{id}/statuses/{uid}`: yalnızca görünen ad). Adı henüz gelmediyse `null`. */
data class CircleMember(val uid: String, val displayName: String?)

/**
 * Bir üyenin bir depreme yanıtı (`circles/{id}/responses/{eventId}_{uid}`, 12d).
 *
 * @property eventLabel "M4.6 · Gölbaşı, Ankara" (deprem diğer üyelerin önbelleğinde olmayabilir).
 * @property intensity [CircleStatus.SAFE] ise 1–5.
 * @property location Konum izni yoksa ya da alınamadıysa `null`.
 */
data class CircleResponseEntry(
    val uid: String,
    val displayName: String?,
    val eventId: String,
    val eventLabel: String?,
    val eventTimeMillis: Long,
    val status: CircleStatus,
    val intensity: Int?,
    val location: Coordinates?,
    val updatedAtMillis: Long?,
)

/** Çembere yazılan deprem yanıtı. */
data class CircleResponse(
    val eventId: String,
    val eventLabel: String?,
    val eventTimeMillis: Long,
    val status: CircleStatus,
    /** [CircleStatus.SAFE] ise 1–5. */
    val intensity: Int?,
    val location: Coordinates?,
)

/** Yanıt verilebilecek bir deprem (kendi cihazımdaki koşula göre). */
data class RespondableQuake(val eventId: String, val label: String, val timeMillis: Long)

/** Panoda bir üye satırı: o depreme yanıtı ya da yanıtsız. */
data class BoardRow(val member: CircleMember, val isMe: Boolean, val response: CircleResponseEntry?)

/**
 * Bir depremin bloğu: tüm üyeler ve o depreme yanıtları.
 *
 * @property canRespond Bu deprem için yanıt verebilir miyim (24 saat + kural ya da 200 km)?
 */
data class QuakeBlock(
    val eventId: String,
    val eventLabel: String?,
    val eventTimeMillis: Long,
    val rows: List<BoardRow>,
    val canRespond: Boolean,
) {
    val respondedCount: Int get() = rows.count { it.response != null }
    val myResponse: CircleResponseEntry? get() = rows.firstOrNull { it.isMe }?.response
}

/** Açık yardım isteği: panonun en üstünde. */
data class OpenHelp(val member: CircleMember, val isMe: Boolean, val response: CircleResponseEntry)

/**
 * Aile Çemberi panosu (12d): depreme göre. [latest] son deprem, [earlier] son 24 saatin diğerleri.
 */
data class CircleBoard(
    val openHelps: List<OpenHelp>,
    val latest: QuakeBlock?,
    val earlier: List<QuakeBlock>,
    val memberCount: Int,
)
