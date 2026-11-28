package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.HouseholdInfo
import com.ilkimeren.sarsinti.data.model.KitChecklist
import com.ilkimeren.sarsinti.data.model.KitCustomItem
import com.ilkimeren.sarsinti.data.model.KitEntry
import com.ilkimeren.sarsinti.data.model.KitItem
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
 */
object KitChecklistBuilder {

    fun build(
        template: List<KitTemplateEntry>,
        household: HouseholdInfo,
        checkedIds: Set<String>,
        customItems: List<KitCustomItem>,
    ): KitChecklist {
        val sections = KitSection.entries.map { section ->
            val templateEntries = template
                .filter { it.section == section }
                .mapNotNull { entry -> entry.toChecklistEntry(household, checkedIds) }
                // sortedBy kararlıdır: aynı öncelikte şablon sırası korunur.
                .sortedBy { if (it.hasEssential()) 0 else 1 }
            val customEntries = customItems
                .filter { it.section == section }
                .map { KitEntry.Single(it.toKitItem()) }
            val entries = templateEntries + customEntries
            val items = entries.flatMap { it.items() }
            KitSectionState(section, entries, KitProgress(items.count { it.isChecked }, items.size))
        }
        val allItems = sections.flatMap { state -> state.entries.flatMap { it.items() } }
        return KitChecklist(
            sections = sections,
            essential = allItems.progressOf(KitPriority.ESSENTIAL),
            recommended = allItems.progressOf(KitPriority.RECOMMENDED),
        )
    }

    fun quantityOf(rule: KitQuantityRule, household: HouseholdInfo): KitQuantity? = when (rule) {
        is KitQuantityRule.Fixed -> KitQuantity.Amount(rule.amount, rule.unit)
        is KitQuantityRule.PerPerson -> KitQuantity.Amount(rule.amountPerPerson * household.personCount, rule.unit)
        is KitQuantityRule.PersonDays -> KitQuantity.PersonDays(household.personCount, rule.days)
        KitQuantityRule.None -> null
    }

    private fun KitTemplateEntry.toChecklistEntry(household: HouseholdInfo, checkedIds: Set<String>): KitEntry? =
        when (this) {
            is KitTemplateEntry.Single ->
                if (item.isApplicable(household)) KitEntry.Single(item.toKitItem(household, checkedIds)) else null
            is KitTemplateEntry.Group -> {
                if (condition != null && !household.has(condition)) {
                    null
                } else {
                    val children = items.filter { it.isApplicable(household) }
                        .map { it.toKitItem(household, checkedIds) }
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

    private fun KitTemplateItem.toKitItem(household: HouseholdInfo, checkedIds: Set<String>) = KitItem(
        key = id,
        templateId = id,
        customId = null,
        customName = null,
        priority = priority,
        quantity = quantityOf(quantity, household),
        isChecked = id in checkedIds,
    )

    private fun KitCustomItem.toKitItem() = KitItem(
        key = "custom-$id",
        templateId = null,
        customId = id,
        customName = name,
        priority = KitPriority.RECOMMENDED,
        quantity = null,
        isChecked = isChecked,
    )

    private fun KitEntry.hasEssential(): Boolean = items().any { it.priority == KitPriority.ESSENTIAL }

    private fun KitEntry.items(): List<KitItem> = when (this) {
        is KitEntry.Single -> listOf(item)
        is KitEntry.Group -> items
    }

    private fun List<KitItem>.progressOf(priority: KitPriority): KitProgress {
        val matching = filter { it.priority == priority }
        return KitProgress(matching.count { it.isChecked }, matching.size)
    }
}
