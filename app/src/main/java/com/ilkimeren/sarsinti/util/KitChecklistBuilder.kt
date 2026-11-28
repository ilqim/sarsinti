package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.ExpiryStatus
import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.model.KitChecklist
import com.ilkimeren.sarsinti.data.model.KitCustomItem
import com.ilkimeren.sarsinti.data.model.KitEntry
import com.ilkimeren.sarsinti.data.model.KitItem
import com.ilkimeren.sarsinti.data.model.KitItemState
import com.ilkimeren.sarsinti.data.model.KitPriority
import com.ilkimeren.sarsinti.data.model.KitProgress
import com.ilkimeren.sarsinti.data.model.KitQuantity
import com.ilkimeren.sarsinti.data.model.KitQuantityRule
import com.ilkimeren.sarsinti.data.model.KitSection
import com.ilkimeren.sarsinti.data.model.KitSectionState
import com.ilkimeren.sarsinti.data.model.KitTemplateEntry
import com.ilkimeren.sarsinti.data.model.KitTemplateItem

/**
 * Şablon + hane bilgisi + işaretler → ekrandaki liste ve ilerleme (08). Saf Kotlin, birim testli.
 *
 * - Hanede olmayan durumların maddeleri (ör. bebek yoksa mama) listeye girmez ve sayılmaz.
 * - Sıra: her sekmede önce Temel satırlar, sonra Önerilen satırlar; her biri şablondaki
 *   (önemliden önemsize) sırayla. İçinde en az bir Temel madde olan grup Temel'lerin arasındadır;
 *   grubun içinde de önce Temel'ler gelir. Kullanıcının eklediği maddeler en sondadır.
 * - O sekmede tek maddesi kalan grup açılır grup olmaz, grubun adıyla düz satır olur.
 * - Miktarlar kişi sayısıyla hesaplanır.
 * - İlerleme Temel ve Önerilen için ayrı tutulur; kullanıcının eklediği maddeler Önerilen sayılır.
 * - Son kullanma tarihi geçmiş madde işaretli olsa da hazır sayılmaz (09).
 */
object KitChecklistBuilder {

    /**
     * @param states Şablon maddelerinin kaydedilmiş durumları (işaret, son kullanma).
     * @param todayEpochDay Bugün (Türkiye saatiyle), son kullanma durumu için.
     */
    fun build(
        template: List<KitTemplateEntry>,
        household: HouseholdInfo,
        states: Map<String, KitItemState>,
        customItems: List<KitCustomItem>,
        todayEpochDay: Long,
    ): KitChecklist {
        val sections = KitSection.entries.map { section ->
            val templateEntries = template
                .filter { it.section == section }
                .mapNotNull { entry -> entry.toChecklistEntry(household, states, todayEpochDay) }
                // sortedBy kararlıdır: aynı öncelikte şablon sırası korunur.
                .sortedBy { if (it.hasEssential()) 0 else 1 }
            val customEntries = customItems
                .filter { it.section == section }
                .map { KitEntry.Single(it.toKitItem(todayEpochDay)) }
            val entries = templateEntries + customEntries
            val items = entries.flatMap { it.items() }
            KitSectionState(section, entries, KitProgress(items.count { it.isReady }, items.size))
        }
        val allItems = sections.flatMap { state -> state.entries.flatMap { it.items() } }
        return KitChecklist(
            sections = sections,
            essential = allItems.progressOf(KitPriority.ESSENTIAL),
            recommended = allItems.progressOf(KitPriority.RECOMMENDED),
            expiredCount = allItems.count { it.expiryStatus == ExpiryStatus.EXPIRED },
            expiringSoonCount = allItems.count { it.expiryStatus == ExpiryStatus.SOON },
        )
    }

    fun quantityOf(rule: KitQuantityRule, household: HouseholdInfo): KitQuantity? = when (rule) {
        is KitQuantityRule.Fixed -> KitQuantity.Amount(rule.amount, rule.unit)
        is KitQuantityRule.PerPerson -> KitQuantity.Amount(rule.amountPerPerson * household.personCount, rule.unit)
        is KitQuantityRule.PersonDays -> KitQuantity.PersonDays(household.personCount, rule.days)
        KitQuantityRule.None -> null
    }

    private fun KitTemplateEntry.toChecklistEntry(
        household: HouseholdInfo,
        states: Map<String, KitItemState>,
        today: Long,
    ): KitEntry? =
        when (this) {
            is KitTemplateEntry.Single ->
                if (item.isApplicable(household)) KitEntry.Single(item.toKitItem(household, states, today)) else null
            is KitTemplateEntry.Group -> {
                if (condition != null && !household.has(condition)) {
                    null
                } else {
                    val children = items.filter { it.isApplicable(household) }
                        .map { it.toKitItem(household, states, today) }
                        .sortedBy { if (it.priority == KitPriority.ESSENTIAL) 0 else 1 }
                    when (children.size) {
                        0 -> null
                        1 -> KitEntry.Single(children.single(), groupId = id)
                        else -> KitEntry.Group(id, children)
                    }
                }
            }
        }

    private fun KitTemplateItem.isApplicable(household: HouseholdInfo): Boolean =
        condition == null || household.has(condition)

    private fun KitTemplateItem.toKitItem(household: HouseholdInfo, states: Map<String, KitItemState>, today: Long): KitItem {
        val state = states[id] ?: KitItemState()
        // Tarih yalnızca izlenen maddelerde geçerli (şablon değişirse eski tarih yok sayılır).
        val expiry = if (tracksExpiry) state.expiryEpochDay else null
        return KitItem(
            key = id,
            templateId = id,
            customId = null,
            customName = null,
            priority = priority,
            quantity = quantityOf(quantity, household),
            isChecked = state.isChecked,
            tracksExpiry = tracksExpiry,
            expiryEpochDay = expiry,
            expiryStatus = KitReminders.status(expiry, today),
        )
    }

    private fun KitCustomItem.toKitItem(today: Long) = KitItem(
        key = "custom-$id",
        templateId = null,
        customId = id,
        customName = name,
        priority = KitPriority.RECOMMENDED,
        quantity = null,
        isChecked = isChecked,
        tracksExpiry = true,
        expiryEpochDay = expiryEpochDay,
        expiryStatus = KitReminders.status(expiryEpochDay, today),
    )

    private fun KitEntry.hasEssential(): Boolean = items().any { it.priority == KitPriority.ESSENTIAL }

    private fun KitEntry.items(): List<KitItem> = when (this) {
        is KitEntry.Single -> listOf(item)
        is KitEntry.Group -> items
    }

    private fun List<KitItem>.progressOf(priority: KitPriority): KitProgress {
        val matching = filter { it.priority == priority }
        return KitProgress(matching.count { it.isReady }, matching.size)
    }
}
