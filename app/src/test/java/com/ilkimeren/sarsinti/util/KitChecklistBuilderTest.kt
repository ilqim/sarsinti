package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.kit.KitTemplate
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.model.KitCustomItem
import com.ilkimeren.sarsinti.data.model.KitEntry
import com.ilkimeren.sarsinti.data.model.ExpiryStatus
import com.ilkimeren.sarsinti.data.model.KitItem
import com.ilkimeren.sarsinti.data.model.KitItemState
import com.ilkimeren.sarsinti.data.model.KitPriority
import com.ilkimeren.sarsinti.data.model.KitQuantity
import com.ilkimeren.sarsinti.data.model.KitSection
import com.ilkimeren.sarsinti.data.model.KitUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KitChecklistBuilderTest {

    private val today = 20_000L

    private fun build(
        household: HouseholdInfo = HouseholdInfo(),
        checked: Set<String> = emptySet(),
        custom: List<KitCustomItem> = emptyList(),
        expiries: Map<String, Long> = emptyMap(),
    ) = KitChecklistBuilder.build(
        KitTemplate.entries,
        household,
        (checked + expiries.keys).associateWith { KitItemState(isChecked = it in checked, expiryEpochDay = expiries[it]) },
        custom,
        today,
    )

    private fun KitEntry.items(): List<KitItem> = if (this is KitEntry.Group) items else listOf((this as KitEntry.Single).item)

    private fun com.ilkimeren.sarsinti.data.model.KitChecklist.allItems(): List<KitItem> =
        sections.flatMap { s -> s.entries.flatMap { it.items() } }

    private fun com.ilkimeren.sarsinti.data.model.KitChecklist.section(section: KitSection) =
        sections.first { it.section == section }

    private fun com.ilkimeren.sarsinti.data.model.KitChecklist.item(id: String) = allItems().firstOrNull { it.templateId == id }

    @Test
    fun `şablon kimlikleri benzersiz`() {
        val ids = KitTemplate.allItems.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `su kişi sayısıyla hesaplanıyor, düdük sabit 1`() {
        val list = build(HouseholdInfo(personCount = 4))
        assertEquals(KitQuantity.Amount(24.0, KitUnit.LITER), list.item("water")!!.quantity)
        assertEquals(KitQuantity.Amount(1.0, KitUnit.PIECE), list.item("whistle")!!.quantity)
        assertEquals(KitQuantity.PersonDays(4, 3), list.item("food")!!.quantity)
    }

    @Test
    fun `hanede olmayan durumların maddeleri listede yok`() {
        val list = build()
        assertNull(list.item("baby_formula"))
        assertNull(list.item("pet_food_water"))
        assertNull(list.item("medication"))
        assertNull(list.item("elderly_medication"))
    }

    @Test
    fun `bebek grubu enkaz altında, içinde önce Temel sonra Önerilen`() {
        val list = build(HouseholdInfo(hasBaby = true, hasMedication = true))
        val rubble = list.section(KitSection.UNDER_RUBBLE)
        assertTrue(rubble.entries.any { it is KitEntry.Single && it.item.templateId == "medication" })
        val baby = rubble.entries.filterIsInstance<KitEntry.Group>().first { it.id == "baby" }
        assertEquals(listOf("baby_formula", "baby_bottle", "diapers", "baby_toy"), baby.items.map { it.templateId })
        assertEquals(KitPriority.RECOMMENDED, baby.items.last().priority)
    }

    @Test
    fun `tek maddesi kalan grup grup adıyla düz satır oluyor`() {
        val list = build(HouseholdInfo(hasDisabled = true, hasPet = true))
        val rubble = list.section(KitSection.UNDER_RUBBLE)
        val disabled = rubble.entries.filterIsInstance<KitEntry.Single>().first { it.item.templateId == "disability_prosthesis" }
        assertEquals("disabled", disabled.groupId)
        val after = list.section(KitSection.AFTER)
        val petCard = after.entries.filterIsInstance<KitEntry.Single>().first { it.item.templateId == "pet_health_card" }
        assertEquals("pet", petCard.groupId)
        // Yaşlının üç maddesi depremden sonra: açılır grup
        val elderly = build(HouseholdInfo(hasElderly = true)).section(KitSection.AFTER)
            .entries.filterIsInstance<KitEntry.Group>().first { it.id == "elderly" }
        assertEquals("elderly_medication", elderly.items.first().templateId)
    }

    @Test
    fun `her sekmede önce Temel satırlar, sonra Önerilenler ve şablon sırası korunuyor`() {
        val all = HouseholdInfo(hasBaby = true, hasElderly = true, hasDisabled = true, hasMedication = true, hasPet = true)
        val rubble = build(all).section(KitSection.UNDER_RUBBLE).entries.map { e ->
            when (e) {
                is KitEntry.Single -> e.item.templateId
                is KitEntry.Group -> e.id
            }
        }
        assertEquals(
            listOf(
                "water", "food", "whistle", "medication", "baby", "flashlight", "pet_food_water",
                "first_aid", "radio", "disability_prosthesis", "batteries",
                "powerbank", "dust_mask", "spare_glasses",
            ),
            rubble,
        )
        val after = build(all).section(KitSection.AFTER).entries.map { e ->
            when (e) {
                is KitEntry.Single -> e.item.templateId
                is KitEntry.Group -> e.id
            }
        }
        assertEquals(
            listOf("blanket", "clothing", "hygiene", "cash", "documents", "elderly", "disability_docs", "pet_health_card", "sturdy_shoes", "tools"),
            after,
        )
    }

    @Test
    fun `ilerleme Temel ve Önerilen için ayrı sayılıyor`() {
        val empty = build()
        val essentialTotal = empty.essential.total
        assertEquals(0, empty.essential.done)
        assertFalse(empty.essential.isComplete)

        val allEssential = empty.allItems().filter { it.priority == KitPriority.ESSENTIAL }.mapNotNull { it.templateId }.toSet()
        val done = build(checked = allEssential)
        assertEquals(essentialTotal, done.essential.done)
        assertTrue(done.essential.isComplete)
        assertEquals(0, done.recommended.done)
    }

    @Test
    fun `hane durumu kapatılınca işaretli madde sayılmıyor ama işaret korunuyor`() {
        val withPet = build(HouseholdInfo(hasPet = true), checked = setOf("pet_food_water"))
        assertEquals(1, withPet.essential.done)
        val withoutPet = build(HouseholdInfo(hasPet = false), checked = setOf("pet_food_water"))
        assertEquals(0, withoutPet.essential.done)
    }

    @Test
    fun `kullanıcının eklediği madde kendi sekmesinde ve Önerilen sayılıyor`() {
        val list = build(custom = listOf(KitCustomItem(7, KitSection.AFTER, "Şarj kablosu", isChecked = true)))
        val after = list.sections.first { it.section == KitSection.AFTER }
        val custom = after.entries.last() as KitEntry.Single
        assertEquals("Şarj kablosu", custom.item.customName)
        assertEquals(1, list.recommended.done)
        assertEquals(1, after.progress.done)
    }

    @Test
    fun `tarihi geçmiş madde işaretli olsa da hazır sayılmıyor, yaklaşan sayılıyor`() {
        val list = build(
            checked = setOf("water", "food"),
            expiries = mapOf("water" to today - 1, "food" to today + 10),
        )
        assertEquals(ExpiryStatus.EXPIRED, list.item("water")!!.expiryStatus)
        assertEquals(ExpiryStatus.SOON, list.item("food")!!.expiryStatus)
        assertEquals(1, list.essential.done)
        assertEquals(1, list.expiredCount)
        assertEquals(1, list.expiringSoonCount)
    }

    @Test
    fun `tarih izlenmeyen maddede kayıtlı tarih yok sayılıyor`() {
        val list = build(checked = setOf("whistle"), expiries = mapOf("whistle" to today - 5))
        assertNull(list.item("whistle")!!.expiryEpochDay)
        assertEquals(ExpiryStatus.OK, list.item("whistle")!!.expiryStatus)
    }
}
