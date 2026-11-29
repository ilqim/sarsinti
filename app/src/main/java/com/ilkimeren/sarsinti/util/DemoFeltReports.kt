package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.FeltReport
import com.ilkimeren.sarsinti.data.model.Province
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Sunum için sahte "Hissettiniz mi?" yanıtları (bağlam 3.7, 11 kararı: yalnızca cihazda, sunucuya gitmez).
 * Merkez üssünün ilçesinde şiddet en yüksek, diğer ilçelerde giderek azalır; büyüklük arttıkça artar.
 */
object DemoFeltReports {

    const val REPORT_COUNT = 40

    /** Demo kayıtları en çok bu kadar ilçeye dağılır. */
    const val DISTRICT_LIMIT = 8

    private const val NOT_FELT_SHARE = 0.2

    fun generate(earthquake: Earthquake, province: Province, random: Random = Random.Default): List<FeltReport> {
        val epicenter = earthquake.district?.takeIf { it in province.districts }
        val others = province.districts.filter { it != epicenter }.shuffled(random)
        val districts = (listOfNotNull(epicenter) + others).take(DISTRICT_LIMIT)
        if (districts.isEmpty()) return emptyList()

        // M2 → ~1,5; M4 → ~3; M5,5+ → 5 (merkezde).
        val baseIntensity = (earthquake.magnitude - 0.5) * 0.75 + 0.5
        return List(REPORT_COUNT) { index ->
            // Merkeze yakın sıradaki ilçeler daha çok yanıt alır.
            val rank = (random.nextDouble().let { it * it } * districts.size).toInt().coerceAtMost(districts.lastIndex)
            val felt = random.nextDouble() >= NOT_FELT_SHARE + rank * 0.03
            val intensity = if (felt) {
                (baseIntensity - rank * 0.35 + random.nextDouble(-0.7, 0.7)).roundToInt()
                    .coerceIn(FeltReport.MIN_INTENSITY, FeltReport.MAX_INTENSITY)
            } else {
                null
            }
            FeltReport(
                uid = "demo-$index",
                felt = felt,
                intensity = intensity,
                province = province.name,
                district = districts[rank],
                isDemo = true,
            )
        }
    }
}
