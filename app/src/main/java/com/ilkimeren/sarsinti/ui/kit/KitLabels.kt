package com.ilkimeren.sarsinti.ui.kit

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ilkimeren.sarsinti.R
import com.ilkimeren.sarsinti.data.model.KitQuantity
import com.ilkimeren.sarsinti.data.model.KitSection
import com.ilkimeren.sarsinti.data.model.KitUnit
import com.ilkimeren.sarsinti.ui.components.formatOneDecimal
import kotlin.math.roundToInt

// Şablon kimlikleri (data/kit/KitTemplate) → ekrandaki metinler.

@StringRes
fun kitItemNameRes(id: String): Int = when (id) {
    "water" -> R.string.kit_item_water
    "whistle" -> R.string.kit_item_whistle
    "flashlight" -> R.string.kit_item_flashlight
    "batteries" -> R.string.kit_item_batteries
    "food" -> R.string.kit_item_food
    "first_aid" -> R.string.kit_item_first_aid
    "radio" -> R.string.kit_item_radio
    "medication" -> R.string.kit_item_medication
    "dust_mask" -> R.string.kit_item_dust_mask
    "powerbank" -> R.string.kit_item_powerbank
    "spare_glasses" -> R.string.kit_item_spare_glasses
    "blanket" -> R.string.kit_item_blanket
    "soap" -> R.string.kit_item_soap
    "disinfectant" -> R.string.kit_item_disinfectant
    "toothbrush_paste" -> R.string.kit_item_toothbrush_paste
    "wet_wipes" -> R.string.kit_item_wet_wipes
    "toilet_paper" -> R.string.kit_item_toilet_paper
    "sanitary_pads" -> R.string.kit_item_sanitary_pads
    "underwear" -> R.string.kit_item_underwear
    "socks" -> R.string.kit_item_socks
    "raincoat" -> R.string.kit_item_raincoat
    "seasonal_clothes" -> R.string.kit_item_seasonal_clothes
    "doc_identity" -> R.string.kit_item_doc_identity
    "doc_property" -> R.string.kit_item_doc_property
    "doc_insurance" -> R.string.kit_item_doc_insurance
    "doc_diploma" -> R.string.kit_item_doc_diploma
    "doc_passport" -> R.string.kit_item_doc_passport
    "doc_bank" -> R.string.kit_item_doc_bank
    "cash" -> R.string.kit_item_cash
    "sturdy_shoes" -> R.string.kit_item_sturdy_shoes
    "pocket_knife" -> R.string.kit_item_pocket_knife
    "scissors" -> R.string.kit_item_scissors
    "duct_tape" -> R.string.kit_item_duct_tape
    "plastic_sheet" -> R.string.kit_item_plastic_sheet
    "paper_pen" -> R.string.kit_item_paper_pen
    "baby_formula" -> R.string.kit_item_baby_formula
    "baby_bottle" -> R.string.kit_item_baby_bottle
    "diapers" -> R.string.kit_item_diapers
    "baby_toy" -> R.string.kit_item_baby_toy
    "elderly_medical_docs" -> R.string.kit_item_elderly_medical_docs
    "elderly_prosthesis" -> R.string.kit_item_elderly_prosthesis
    "elderly_medication" -> R.string.kit_item_elderly_medication
    "disability_docs" -> R.string.kit_item_disability_docs
    "disability_prosthesis" -> R.string.kit_item_disability_prosthesis
    "pet_food_water" -> R.string.kit_item_pet_food_water
    "pet_health_card" -> R.string.kit_item_pet_health_card
    else -> R.string.kit_item_unknown
}

/** Maddenin altında gösterilecek açıklama; yoksa `null`. */
@StringRes
fun kitItemNoteRes(id: String): Int? = when (id) {
    "water" -> R.string.kit_note_water
    "food" -> R.string.kit_note_food
    "medication" -> R.string.kit_note_medication
    else -> null
}

@StringRes
fun kitGroupTitleRes(id: String): Int = when (id) {
    "hygiene" -> R.string.kit_group_hygiene
    "clothing" -> R.string.kit_group_clothing
    "documents" -> R.string.kit_group_documents
    "tools" -> R.string.kit_group_tools
    "baby" -> R.string.kit_group_baby
    "elderly" -> R.string.kit_group_elderly
    "disabled" -> R.string.kit_group_disabled
    "pet" -> R.string.kit_group_pet
    else -> R.string.kit_item_unknown
}

/** Listenin başlığı: "Enkaz altında gerekenler". */
@StringRes
fun KitSection.titleRes(): Int = when (this) {
    KitSection.UNDER_RUBBLE -> R.string.kit_section_under_rubble
    KitSection.AFTER -> R.string.kit_section_after
}

/** Sekme adı (tek satıra sığsın diye kısa): "Enkaz altında". */
@StringRes
fun KitSection.tabTitleRes(): Int = when (this) {
    KitSection.UNDER_RUBBLE -> R.string.kit_tab_under_rubble
    KitSection.AFTER -> R.string.kit_tab_after
}

@Composable
fun kitQuantityText(quantity: KitQuantity): String = when (quantity) {
    is KitQuantity.PersonDays -> stringResource(R.string.kit_quantity_person_days, quantity.persons, quantity.days)
    is KitQuantity.Amount -> {
        val whole = quantity.amount.roundToInt()
        val isWhole = kotlin.math.abs(quantity.amount - whole) < 1e-9
        when (quantity.unit) {
            KitUnit.LITER -> stringResource(
                R.string.kit_quantity_liter,
                if (isWhole) whole.toString() else formatOneDecimal(quantity.amount),
            )
            KitUnit.PIECE -> stringResource(R.string.kit_quantity_piece, whole)
            KitUnit.PAIR -> stringResource(R.string.kit_quantity_pair, whole)
            KitUnit.SET -> stringResource(R.string.kit_quantity_set, whole)
        }
    }
}
