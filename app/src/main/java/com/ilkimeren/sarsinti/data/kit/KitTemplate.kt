package com.ilkimeren.sarsinti.data.kit

import com.ilkimeren.sarsinti.data.model.HouseholdCondition
import com.ilkimeren.sarsinti.data.model.KitPriority.ESSENTIAL
import com.ilkimeren.sarsinti.data.model.KitPriority.RECOMMENDED
import com.ilkimeren.sarsinti.data.model.KitQuantityRule
import com.ilkimeren.sarsinti.data.model.KitSection.AFTER
import com.ilkimeren.sarsinti.data.model.KitSection.UNDER_RUBBLE
import com.ilkimeren.sarsinti.data.model.KitTemplateEntry
import com.ilkimeren.sarsinti.data.model.KitTemplateEntry.Group
import com.ilkimeren.sarsinti.data.model.KitTemplateEntry.Single
import com.ilkimeren.sarsinti.data.model.KitTemplateItem
import com.ilkimeren.sarsinti.data.model.KitUnit

/**
 * Afet ve acil durum çantası şablonu (08, kullanıcıyla birlikte belirlendi).
 *
 * Kaynaklar: AFAD'ın Afet ve Acil Durum Çantası listesi (Temel maddelerin ve hane durumuna göre
 * eklenenlerin tamamı); toz maskesi ve yedek gözlük Kızılhaç'ın deprem anı listesinden; su miktarı
 * (kişi başı günde 2 L) EFSA ve Sphere'deki günlük içme suyu ihtiyacına göre. Ekranda kaynak
 * olarak "AFAD ve uluslararası afet kuruluşları" yazılır.
 *
 * Kurallar: AFAD'da geçen hiçbir madde silinmez; AFAD'da olmayanlar yalnızca "Önerilen" olabilir.
 * Kimlikler kalıcıdır: değiştirilirse kullanıcının işaretleri kaybolur.
 */
object KitTemplate {

    /** 72 saat. */
    const val DAYS = 3

    /** Kişi başı günlük içme suyu (L). */
    const val WATER_LITERS_PER_PERSON_PER_DAY = 2.0

    /**
     * Sıra önemlidir (08, kullanıcıyla belirlendi): her sekmede maddeler önemliden önemsize yazılır.
     * Ekranda önce Temel'ler, sonra Önerilen'ler gösterilir (`KitChecklistBuilder` sırayı koruyarak
     * ayırır); grupların içinde de önce Temel'ler gelir.
     */
    val entries: List<KitTemplateEntry> = listOf(
        // ---------- Enkaz altında gerekenler: Temel ----------
        Single(UNDER_RUBBLE, item("water", ESSENTIAL, KitQuantityRule.PerPerson(WATER_LITERS_PER_PERSON_PER_DAY * DAYS, KitUnit.LITER), tracksExpiry = true)),
        Single(UNDER_RUBBLE, item("food", ESSENTIAL, KitQuantityRule.PersonDays(DAYS), tracksExpiry = true)),
        Single(UNDER_RUBBLE, item("whistle", ESSENTIAL, KitQuantityRule.Fixed(1.0, KitUnit.PIECE))),
        Single(UNDER_RUBBLE, item("medication", ESSENTIAL, condition = HouseholdCondition.MEDICATION, tracksExpiry = true)),
        Group(
            UNDER_RUBBLE,
            "baby",
            listOf(
                item("baby_formula", ESSENTIAL, tracksExpiry = true),
                item("baby_bottle", ESSENTIAL),
                item("diapers", ESSENTIAL),
                item("baby_toy", RECOMMENDED),
            ),
            condition = HouseholdCondition.BABY,
        ),
        Single(UNDER_RUBBLE, item("flashlight", ESSENTIAL, KitQuantityRule.Fixed(1.0, KitUnit.PIECE))),
        Group(UNDER_RUBBLE, "pet", listOf(item("pet_food_water", ESSENTIAL, tracksExpiry = true)), condition = HouseholdCondition.PET),
        Single(UNDER_RUBBLE, item("first_aid", ESSENTIAL, KitQuantityRule.Fixed(1.0, KitUnit.PIECE), tracksExpiry = true)),
        Single(UNDER_RUBBLE, item("radio", ESSENTIAL, KitQuantityRule.Fixed(1.0, KitUnit.PIECE))),
        Group(UNDER_RUBBLE, "disabled", listOf(item("disability_prosthesis", ESSENTIAL)), condition = HouseholdCondition.DISABLED),
        Single(UNDER_RUBBLE, item("batteries", ESSENTIAL, tracksExpiry = true)),

        // ---------- Enkaz altında gerekenler: Önerilen ----------
        Single(UNDER_RUBBLE, item("powerbank", RECOMMENDED, KitQuantityRule.Fixed(1.0, KitUnit.PIECE))),
        Single(UNDER_RUBBLE, item("dust_mask", RECOMMENDED, KitQuantityRule.PerPerson(1.0, KitUnit.PIECE))),
        Single(UNDER_RUBBLE, item("spare_glasses", RECOMMENDED)),

        // ---------- Depremden sonra gerekenler: Temel ----------
        Single(AFTER, item("blanket", ESSENTIAL, KitQuantityRule.PerPerson(1.0, KitUnit.PIECE))),
        Group(
            AFTER,
            "clothing",
            listOf(
                item("seasonal_clothes", ESSENTIAL, KitQuantityRule.PerPerson(1.0, KitUnit.SET)),
                item("underwear", ESSENTIAL, KitQuantityRule.PerPerson(1.0, KitUnit.SET)),
                item("socks", ESSENTIAL, KitQuantityRule.PerPerson(1.0, KitUnit.PAIR)),
                item("raincoat", ESSENTIAL, KitQuantityRule.PerPerson(1.0, KitUnit.PIECE)),
            ),
        ),
        Group(
            AFTER,
            "hygiene",
            listOf(
                item("toilet_paper", ESSENTIAL),
                item("wet_wipes", ESSENTIAL),
                item("sanitary_pads", ESSENTIAL),
                item("disinfectant", ESSENTIAL),
                item("soap", ESSENTIAL),
                item("toothbrush_paste", ESSENTIAL, KitQuantityRule.PerPerson(1.0, KitUnit.SET)),
            ),
        ),
        Single(AFTER, item("cash", ESSENTIAL)),
        Group(
            AFTER,
            "documents",
            listOf(
                // Kimlik herkeste var: Temel. Diğerleri herkeste olmayabilir: Önerilen.
                item("doc_identity", ESSENTIAL),
                item("doc_property", RECOMMENDED),
                item("doc_insurance", RECOMMENDED),
                item("doc_passport", RECOMMENDED),
                item("doc_bank", RECOMMENDED),
                item("doc_diploma", RECOMMENDED),
            ),
        ),
        Group(
            AFTER,
            "elderly",
            listOf(
                item("elderly_medication", ESSENTIAL, tracksExpiry = true),
                item("elderly_medical_docs", ESSENTIAL),
                item("elderly_prosthesis", ESSENTIAL),
            ),
            condition = HouseholdCondition.ELDERLY,
        ),
        Group(AFTER, "disabled", listOf(item("disability_docs", ESSENTIAL)), condition = HouseholdCondition.DISABLED),
        Group(AFTER, "pet", listOf(item("pet_health_card", ESSENTIAL)), condition = HouseholdCondition.PET),

        // ---------- Depremden sonra gerekenler: Önerilen ----------
        Single(AFTER, item("sturdy_shoes", RECOMMENDED, KitQuantityRule.PerPerson(1.0, KitUnit.PAIR))),
        Group(
            AFTER,
            "tools",
            listOf(
                item("pocket_knife", RECOMMENDED),
                item("plastic_sheet", RECOMMENDED),
                item("duct_tape", RECOMMENDED),
                item("scissors", RECOMMENDED),
                item("paper_pen", RECOMMENDED),
            ),
        ),
    )

    /** Maddenin içinde bulunduğu grubun hane durumu koşulu (ör. mama → bebek); yoksa `null`. */
    fun groupConditionOf(itemId: String): HouseholdCondition? =
        entries.filterIsInstance<Group>().firstOrNull { group -> group.items.any { it.id == itemId } }?.condition

    /** Tüm şablon maddeleri (gruplar açılmış). */
    val allItems: List<KitTemplateItem> = entries.flatMap { entry ->
        when (entry) {
            is Single -> listOf(entry.item)
            is Group -> entry.items
        }
    }

    private fun item(
        id: String,
        priority: com.ilkimeren.sarsinti.data.model.KitPriority,
        quantity: KitQuantityRule = KitQuantityRule.None,
        condition: HouseholdCondition? = null,
        tracksExpiry: Boolean = false,
    ) = KitTemplateItem(id, priority, quantity, condition, tracksExpiry)
}
