package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.BoardRow
import com.ilkimeren.sarsinti.data.model.Circle
import com.ilkimeren.sarsinti.data.model.CircleBoard
import com.ilkimeren.sarsinti.data.model.CircleMember
import com.ilkimeren.sarsinti.data.model.CircleResponseEntry
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.OpenHelp
import com.ilkimeren.sarsinti.data.model.QuakeBlock
import com.ilkimeren.sarsinti.data.model.RespondableQuake
import kotlin.random.Random

/** Davet kodu: 6 rakam (bağlam 3.8). Firestore kuralı da `[0-9]{6}` ister. */
object InviteCode {
    const val LENGTH = 6

    fun generate(random: Random = Random.Default): String =
        (1..LENGTH).joinToString("") { random.nextInt(10).toString() }

    /** Kullanıcının yazdığından rakamları alır ("123 456" → "123456"). */
    fun normalize(input: String): String = input.filter { it in '0'..'9' }

    fun isValid(code: String): Boolean = code.length == LENGTH && code.all { it in '0'..'9' }
}

/**
 * Aile Çemberi panosunu kurar (12d): yanıtlar depreme göre gruplanır, her depremde tüm üyeler
 * listelenir. Yalnızca son 24 saatin depremleri (deprem zamanına göre) gösterilir.
 */
object CircleBoardBuilder {

    /** Pano penceresi: yanıt penceresiyle aynı, 24 saat. */
    const val WINDOW_MILLIS: Long = FeltEligibilityChecker.WINDOW_MILLIS

    fun build(
        circle: Circle,
        members: List<CircleMember>,
        responses: List<CircleResponseEntry>,
        respondable: List<RespondableQuake>,
        myUid: String,
        nowMillis: Long,
    ): CircleBoard {
        val since = nowMillis - WINDOW_MILLIS
        val names = members.associate { it.uid to it.displayName }
        val circleMembers = circle.memberUids.map { CircleMember(it, names[it]) }
        val recent = responses.filter { it.uid in circle.memberUids && it.eventTimeMillis >= since }

        // Deprem bilgisi: yanıtlardan ya da benim yanıt verebileceğim depremlerden.
        val events = linkedMapOf<String, Pair<String?, Long>>()
        recent.forEach { events.getOrPut(it.eventId) { it.eventLabel to it.eventTimeMillis } }
        respondable.filter { it.timeMillis >= since }.forEach { events[it.eventId] = it.label to it.timeMillis }
        val respondableIds = respondable.map { it.eventId }.toSet()

        val blocks = events.map { (eventId, info) ->
            val byUid = recent.filter { it.eventId == eventId }.associateBy { it.uid }
            QuakeBlock(
                eventId = eventId,
                eventLabel = info.first,
                eventTimeMillis = info.second,
                rows = circleMembers
                    .map { BoardRow(it, it.uid == myUid, byUid[it.uid]) }
                    .sortedWith(compareBy<BoardRow>({ !it.isMe }, { rank(it.response?.status) }, { it.member.displayName.orEmpty() })),
                canRespond = eventId in respondableIds,
            )
        }.sortedByDescending { it.eventTimeMillis }

        val openHelps = recent
            .filter { it.status == CircleStatus.HELP }
            .sortedByDescending { it.updatedAtMillis ?: it.eventTimeMillis }
            .map { OpenHelp(CircleMember(it.uid, names[it.uid] ?: it.displayName), it.uid == myUid, it) }

        return CircleBoard(
            openHelps = openHelps,
            latest = blocks.firstOrNull(),
            earlier = blocks.drop(1),
            memberCount = circle.memberUids.size,
        )
    }

    private fun rank(status: CircleStatus?): Int = when (status) {
        CircleStatus.HELP -> 0
        CircleStatus.SAFE, CircleStatus.RESOLVED -> 1
        CircleStatus.NOT_FELT -> 2
        null -> 3
    }
}

/** Harita bağlantısı yedeği ("Haritada göster", harita uygulaması yoksa tarayıcı). */
object CircleMaps {
    fun mapsUrl(latitude: Double, longitude: Double): String =
        "https://maps.google.com/?q=${formatCoordinate(latitude)},${formatCoordinate(longitude)}"

    private fun formatCoordinate(value: Double): String = String.format(java.util.Locale.ROOT, "%.5f", value)
}
