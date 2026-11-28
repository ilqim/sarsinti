package com.ilkimeren.sarsinti.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Gerçek AFAD yanıtı (`sample_response.json`, 28.11.2026) ile ayrıştırma ve dönüşüm testleri. */
class AfadEventParsingTest {

    private fun readSample(): String =
        checkNotNull(javaClass.classLoader?.getResource("sample_response.json")) {
            "sample_response.json test kaynaklarında bulunamadı"
        }.readText()

    private fun parse(json: String): List<AfadEventDto> = AfadJson.decodeFromString(json)

    @Test
    fun `örnek yanıttaki tüm kayıtlar ayrıştırılıyor`() {
        val events = parse(readSample())

        assertEquals(20, events.size)
        val first = events.first()
        assertEquals("735659", first.eventId)
        assertEquals("2026-11-28T10:32:52", first.date)
        assertEquals("1.5", first.magnitude)
        assertEquals("ML", first.type)
        assertEquals("Marmaris (Muğla)", first.location)
        assertEquals("Çamlı", first.neighborhood)
        assertEquals(false, first.isEventUpdate)
        assertNull(first.lastUpdateDate)
    }

    @Test
    fun `boş mahalle alanı null olarak okunuyor`() {
        val sea = parse(readSample()).single { it.eventId == "735641" }

        assertNull(sea.neighborhood)
        assertEquals("Milas", sea.district)
    }

    @Test
    fun `örnek yanıttaki tüm kayıtlar Entity'ye dönüşüyor`() {
        val entities = parse(readSample()).mapNotNull { it.toEntityOrNull() }

        assertEquals(20, entities.size)
        val first = entities.first()
        assertEquals("735659", first.eventId)
        assertEquals(Instant.parse("2026-11-28T10:32:52Z").toEpochMilli(), first.dateUtc)
        assertEquals(36.96433, first.latitude, 1e-9)
        assertEquals(28.236, first.longitude, 1e-9)
        assertEquals(6.7, first.depthKm, 1e-9)
        assertEquals(1.5, first.magnitude, 1e-9)
        assertEquals("ML", first.magnitudeType)
        assertEquals("Muğla", first.province)
        assertEquals("Marmaris", first.district)
    }

    @Test
    fun `örnek yanıt zamana göre azalan sırada`() {
        val times = parse(readSample()).mapNotNull { it.toEntityOrNull()?.dateUtc }

        assertEquals(times.sortedDescending(), times)
    }

    @Test
    fun `tırnaksız sayılar ve bilinmeyen alanlar sorun çıkarmıyor`() {
        val json = """
            [{"eventID":"1","date":"2026-11-28T10:00:00","latitude":39.9,"longitude":32.8,
              "depth":7,"magnitude":4.2,"type":"Mw","yeniAlan":"x"}]
        """.trimIndent()

        val entity = parse(json).single().toEntityOrNull()

        assertEquals(4.2, entity!!.magnitude, 1e-9)
        assertEquals(7.0, entity.depthKm, 1e-9)
        assertEquals("", entity.location)
        assertNull(entity.province)
    }

    @Test
    fun `zorunlu alanı bozuk kayıt atlanıyor`() {
        val base = AfadEventDto(
            eventId = "1",
            date = "2026-11-28T10:00:00",
            latitude = "39.9",
            longitude = "32.8",
            depth = "7",
            magnitude = "4.2",
        )

        assertTrue(base.toEntityOrNull() != null)
        assertNull(base.copy(eventId = " ").toEntityOrNull())
        assertNull(base.copy(date = "dün").toEntityOrNull())
        assertNull(base.copy(latitude = "").toEntityOrNull())
        assertNull(base.copy(magnitude = "NaN").toEntityOrNull())
    }
}
