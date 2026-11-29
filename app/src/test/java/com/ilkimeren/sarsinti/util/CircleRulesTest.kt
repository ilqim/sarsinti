package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Circle
import com.ilkimeren.sarsinti.data.model.CircleMember
import com.ilkimeren.sarsinti.data.model.CircleResponseEntry
import com.ilkimeren.sarsinti.data.model.CircleStatus
import com.ilkimeren.sarsinti.data.model.RespondableQuake
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CircleRulesTest {

    @Test
    fun `davet kodu 6 rakam`() {
        repeat(50) {
            val code = InviteCode.generate(Random(it))
            assertTrue(code, InviteCode.isValid(code))
        }
    }

    @Test
    fun `davet kodu normalleştirme ve doğrulama`() {
        assertEquals("012345", InviteCode.normalize(" 012 345 "))
        assertTrue(InviteCode.isValid("012345"))
        assertFalse(InviteCode.isValid("12345"))
        assertFalse(InviteCode.isValid("1234567"))
        assertFalse(InviteCode.isValid("12a456"))
    }

    private val hour = 60L * 60 * 1000
    private val now = 100 * hour
    private val circle = Circle("c", "Aile", "me", "123456", listOf("me", "ayse", "mehmet", "zeynep"))
    private val members = listOf(
        CircleMember("me", "İlkim"),
        CircleMember("ayse", "Ayşe"),
        CircleMember("mehmet", "Mehmet"),
        CircleMember("zeynep", "Zeynep"),
    )

    private fun response(uid: String, eventId: String, eventTime: Long, status: CircleStatus, at: Long = eventTime + 60_000) =
        CircleResponseEntry(uid, null, eventId, "M · $eventId", eventTime, status, null, null, at)

    @Test
    fun `yanıtlar depreme göre gruplanır, son deprem en üstte`() {
        val board = CircleBoardBuilder.build(
            circle,
            members,
            listOf(
                response("ayse", "X", now - 3 * hour, CircleStatus.SAFE),
                response("mehmet", "Y", now - hour, CircleStatus.NOT_FELT),
                response("zeynep", "Y", now - hour, CircleStatus.SAFE),
            ),
            respondable = emptyList(),
            myUid = "me",
            nowMillis = now,
        )
        assertEquals("Y", board.latest?.eventId)
        assertEquals(listOf("X"), board.earlier.map { it.eventId })
        // Y bloğunda Ayşe yanıtsız görünür (X'teki yanıtı karışmaz).
        val y = board.latest!!
        assertEquals(2, y.respondedCount)
        assertNull(y.rows.first { it.member.uid == "ayse" }.response)
        // Önce ben, sonra güvende, hissetmedi, yanıtsız.
        assertEquals(listOf("me", "zeynep", "mehmet", "ayse"), y.rows.map { it.member.uid })
        assertEquals(4, board.memberCount)
    }

    @Test
    fun `yardım isteği sonraki depremin yanıtıyla silinmez`() {
        val board = CircleBoardBuilder.build(
            circle,
            members,
            listOf(
                response("ayse", "X", now - 3 * hour, CircleStatus.HELP),
                response("ayse", "Y", now - hour, CircleStatus.NOT_FELT),
            ),
            respondable = emptyList(),
            myUid = "me",
            nowMillis = now,
        )
        assertEquals(1, board.openHelps.size)
        assertEquals("Ayşe", board.openHelps.first().member.displayName)
        assertEquals("X", board.openHelps.first().response.eventId)
    }

    @Test
    fun `artık güvende diyen yardım listesinden çıkar`() {
        val board = CircleBoardBuilder.build(
            circle, members, listOf(response("ayse", "X", now - hour, CircleStatus.RESOLVED)), emptyList(), "me", now,
        )
        assertTrue(board.openHelps.isEmpty())
    }

    @Test
    fun `24 saatten eski depremler ve üye olmayanların yanıtları görünmez`() {
        val board = CircleBoardBuilder.build(
            circle,
            members,
            listOf(
                response("ayse", "OLD", now - 25 * hour, CircleStatus.HELP),
                response("stranger", "Z", now - hour, CircleStatus.SAFE),
            ),
            respondable = emptyList(),
            myUid = "me",
            nowMillis = now,
        )
        assertNull(board.latest)
        assertTrue(board.openHelps.isEmpty())
    }

    @Test
    fun `yanıt verebileceğim deprem kimse yanıt vermese de görünür`() {
        val board = CircleBoardBuilder.build(
            circle,
            members,
            listOf(response("ayse", "X", now - 3 * hour, CircleStatus.SAFE)),
            respondable = listOf(RespondableQuake("NEW", "M4.6 · Gölbaşı, Ankara", now - 10 * 60_000)),
            myUid = "me",
            nowMillis = now,
        )
        assertEquals("NEW", board.latest?.eventId)
        assertTrue(board.latest!!.canRespond)
        assertEquals(0, board.latest!!.respondedCount)
        assertFalse(board.earlier.first().canRespond)
    }

    @Test
    fun `harita bağlantısı nokta ile`() {
        assertEquals("https://maps.google.com/?q=39.92000,32.85410", CircleMaps.mapsUrl(39.92, 32.8541))
    }
}
