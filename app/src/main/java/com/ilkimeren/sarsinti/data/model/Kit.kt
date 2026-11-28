package com.ilkimeren.sarsinti.data.model

/** Çanta listesinin iki sekmesi (08, kullanıcı kararı). */
enum class KitSection {
    /** Enkaz altında işe yarayacaklar (su, düdük, fener…). */
    UNDER_RUBBLE,

    /** Enkazdan çıktıktan sonra gerekecekler (battaniye, giysi, belgeler…). */
    AFTER,
}

/** "Temel": AFAD'ın söylediği, birden fazla kaynakta tekrarlanan; "Önerilen": olsa iyi olur. */
enum class KitPriority { ESSENTIAL, RECOMMENDED }

/** Bir maddenin listede görünmesi için hanede bulunması gereken durum. */
enum class HouseholdCondition { BABY, ELDERLY, DISABLED, MEDICATION, PET }

/**
 * Hane bilgileri (08). Yalnızca cihazda saklanır ve yalnızca çanta içeriğini hazırlamak için
 * kullanılır.
 */
data class HouseholdInfo(
    val personCount: Int = 1,
    val hasBaby: Boolean = false,
    val hasElderly: Boolean = false,
    val hasDisabled: Boolean = false,
    val hasMedication: Boolean = false,
    val hasPet: Boolean = false,
) {
    fun has(condition: HouseholdCondition): Boolean = when (condition) {
        HouseholdCondition.BABY -> hasBaby
        HouseholdCondition.ELDERLY -> hasElderly
        HouseholdCondition.DISABLED -> hasDisabled
        HouseholdCondition.MEDICATION -> hasMedication
        HouseholdCondition.PET -> hasPet
    }

    companion object {
        const val MIN_PERSONS = 1
        const val MAX_PERSONS = 12
    }
}

/** Miktar birimi; ekrandaki metni arayüz katmanı seçer. */
enum class KitUnit { PIECE, PAIR, SET, LITER }

/** Şablondaki miktar kuralı. */
sealed interface KitQuantityRule {
    /** Hanenin büyüklüğünden bağımsız sabit miktar. */
    data class Fixed(val amount: Double, val unit: KitUnit) : KitQuantityRule

    /** Kişi sayısıyla çarpılır (ör. su: kişi başı 6 L). */
    data class PerPerson(val amountPerPerson: Double, val unit: KitUnit) : KitQuantityRule

    /** Kişi başı gün sayısı kadar (gıda: "4 kişi × 3 gün"). */
    data class PersonDays(val days: Int) : KitQuantityRule

    /** Miktar gösterilmez. */
    data object None : KitQuantityRule
}

/** Hesaplanmış miktar. */
sealed interface KitQuantity {
    data class Amount(val amount: Double, val unit: KitUnit) : KitQuantity
    data class PersonDays(val persons: Int, val days: Int) : KitQuantity
}

/**
 * Şablondaki bir malzeme. [id] kalıcıdır (işaretler bu kimlikle saklanır); adı arayüz bulur.
 * [tracksExpiry]: son kullanma tarihi girilebilir (su, gıda, ilaç, pil…; 09).
 */
data class KitTemplateItem(
    val id: String,
    val priority: KitPriority,
    val quantity: KitQuantityRule = KitQuantityRule.None,
    val condition: HouseholdCondition? = null,
    val tracksExpiry: Boolean = false,
)

/** Bir şablon maddesinin kaydedilmiş durumu. [expiryEpochDay]: son kullanma günü (`LocalDate.toEpochDay`). */
data class KitItemState(
    val isChecked: Boolean = false,
    val expiryEpochDay: Long? = null,
)

/** Son kullanma durumu (09). */
enum class ExpiryStatus {
    /** Tarih girilmemiş ya da 30 günden fazla var. */
    OK,

    /** 30 gün ya da daha az kaldı. */
    SOON,

    /** Tarih geçti: madde hazır sayılmaz. */
    EXPIRED,
}

/** Şablonun bir satırı: tek malzeme ya da açılır grup (ör. hijyen malzemeleri). */
sealed interface KitTemplateEntry {
    val section: KitSection

    data class Single(override val section: KitSection, val item: KitTemplateItem) : KitTemplateEntry

    data class Group(
        override val section: KitSection,
        val id: String,
        val items: List<KitTemplateItem>,
        val condition: HouseholdCondition? = null,
    ) : KitTemplateEntry
}

/** Kullanıcının eklediği malzeme; "Önerilen" sayılır. Son kullanma tarihi girilebilir. */
data class KitCustomItem(
    val id: Long,
    val section: KitSection,
    val name: String,
    val isChecked: Boolean,
    val expiryEpochDay: Long? = null,
)

// ---------- Hesaplanmış liste (ekranın gördüğü) ----------

/** Listede bir malzeme. Şablon maddesinde [templateId], kullanıcı maddesinde [customId] dolu. */
data class KitItem(
    val key: String,
    val templateId: String?,
    val customId: Long?,
    val customName: String?,
    val priority: KitPriority,
    val quantity: KitQuantity?,
    val isChecked: Boolean,
    val tracksExpiry: Boolean = false,
    val expiryEpochDay: Long? = null,
    val expiryStatus: ExpiryStatus = ExpiryStatus.OK,
) {
    /** İşaretli ve tarihi geçmemiş: hazırlıkta sayılır. */
    val isReady: Boolean get() = isChecked && expiryStatus != ExpiryStatus.EXPIRED
}

sealed interface KitEntry {
    /**
     * Tek satır. [groupId] doluysa satır, o sekmede tek maddesi kalan bir gruptan gelir ve başında
     * grubun adı yazar ("Engelli birey için: Yedek protez veya cihaz").
     */
    data class Single(val item: KitItem, val groupId: String? = null) : KitEntry
    /** Açılır grup (o sekmede en az iki maddesi olan). Etiket grup satırında değil, maddelerde. */
    data class Group(val id: String, val items: List<KitItem>) : KitEntry {
        val readyCount: Int get() = items.count { it.isReady }
    }
}

/** Bir öncelikteki ilerleme: [done] / [total]. */
data class KitProgress(val done: Int, val total: Int) {
    val isComplete: Boolean get() = total > 0 && done >= total
    val fraction: Float get() = if (total == 0) 0f else done.toFloat() / total
}

data class KitSectionState(
    val section: KitSection,
    val entries: List<KitEntry>,
    val progress: KitProgress,
)

data class KitChecklist(
    val sections: List<KitSectionState>,
    val essential: KitProgress,
    val recommended: KitProgress,
    /** Tarihi geçmiş malzeme sayısı (hazır sayılmazlar). */
    val expiredCount: Int = 0,
    /** Tarihine 30 gün ya da daha az kalan malzeme sayısı. */
    val expiringSoonCount: Int = 0,
)
