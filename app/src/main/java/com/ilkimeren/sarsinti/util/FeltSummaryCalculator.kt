package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.DistrictFelt
import com.ilkimeren.sarsinti.data.model.FeltReport
import com.ilkimeren.sarsinti.data.model.FeltSummary
import java.text.Collator
import java.util.Locale

/**
 * Hissedilme özeti (bağlam 3.7). Cloud Functions olmadığı için istemcide hesaplanır:
 * kayıtlar ilçeye göre gruplanır, hissedenlerin ortalama şiddeti bulunur.
 */
object FeltSummaryCalculator {

    /** "En çok hissedilen" cümlesine girmek için bir ilçedeki en az yanıt (tek kişi yanıltmasın). */
    const val MIN_REPORTS_FOR_MOST_FELT = 2

    /** Cümledeki en fazla ilçe sayısı. */
    const val MOST_FELT_LIMIT = 2

    private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("tr-TR"))

    fun summarize(reports: List<FeltReport>): FeltSummary {
        val felt = reports.filter { it.felt && it.intensity != null }
        val districts = felt
            .filter { !it.district.isNullOrBlank() }
            .groupBy { it.province to it.district!! }
            .map { (key, group) ->
                DistrictFelt(
                    province = key.first,
                    district = key.second,
                    averageIntensity = group.map { it.intensity!! }.average(),
                    count = group.size,
                )
            }
            .sortedWith(
                compareByDescending<DistrictFelt> { it.averageIntensity }
                    .thenByDescending { it.count }
                    .thenComparator { a, b -> collator.compare(a.district, b.district) },
            )
        val mostFelt = districts
            .filter { it.count >= MIN_REPORTS_FOR_MOST_FELT }
            .ifEmpty { districts }
            .take(MOST_FELT_LIMIT)
        return FeltSummary(
            total = reports.size,
            feltCount = felt.size,
            notFeltCount = reports.count { !it.felt },
            districts = districts,
            mostFelt = mostFelt,
            includesDemo = reports.any { it.isDemo },
        )
    }
}
