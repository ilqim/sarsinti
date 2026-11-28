package com.ilkimeren.sarsinti.util

import com.ilkimeren.sarsinti.data.model.CountBucket
import com.ilkimeren.sarsinti.data.model.Earthquake
import com.ilkimeren.sarsinti.data.model.EarthquakeStatistics
import com.ilkimeren.sarsinti.data.model.HomeLocation
import com.ilkimeren.sarsinti.data.model.MagnitudeCount
import com.ilkimeren.sarsinti.data.model.NearbyEarthquake
import com.ilkimeren.sarsinti.data.model.ProvinceCount
import com.ilkimeren.sarsinti.data.model.RegionSummary
import com.ilkimeren.sarsinti.data.model.StatisticsPeriod
import java.text.Collator
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * İstatistik hesapları (bağlam 3.5). Saf Kotlin, birim testli; Cloud Functions olmadan istemcide.
 *
 * Çubuklar Türkiye saatine göre takvim saatleri/günleridir: "son 7 gün" = bugün ve önceki 6 gün,
 * "son 24 saat" = şu anki saat ve önceki 23 saat.
 */
object StatisticsCalculator {

    const val TOP_PROVINCE_COUNT = 10

    /** "Bölgen" özetinin yarıçapı (km). */
    const val REGION_RADIUS_KM = 100

    /** Dönemin ilk çubuğunun başlangıcı, epoch milisaniye. Önbellek sorgusu buradan başlar. */
    fun periodStartMillis(nowMillis: Long, period: StatisticsPeriod, zone: ZoneId = TurkeyTime.ZONE): Long =
        bucketStarts(nowMillis, period, zone).first().atZone(zone).toInstant().toEpochMilli()

    fun calculate(
        earthquakes: List<Earthquake>,
        nowMillis: Long,
        period: StatisticsPeriod,
        zone: ZoneId = TurkeyTime.ZONE,
        topProvinceCount: Int = TOP_PROVINCE_COUNT,
        home: HomeLocation? = null,
        regionRadiusKm: Int = REGION_RADIUS_KM,
    ): EarthquakeStatistics {
        val starts = bucketStarts(nowMillis, period, zone)
        val unit = if (period.isHourly) ChronoUnit.HOURS else ChronoUnit.DAYS
        val periodStart = starts.first()
        val periodEnd = starts.last().plus(1, unit)

        val inPeriod = earthquakes.filter {
            val time = localDateTime(it.timeMillis, zone)
            !time.isBefore(periodStart) && time.isBefore(periodEnd)
        }
        val countsByBucket = inPeriod.groupingBy { localDateTime(it.timeMillis, zone).truncatedTo(unit) }.eachCount()
        val buckets = starts.map { start -> CountBucket(start = start, count = countsByBucket[start] ?: 0) }

        val countsByLevel = inPeriod.groupingBy { MagnitudeLevel.from(it.magnitude) }.eachCount()
        val magnitudes = MagnitudeLevel.entries.map { MagnitudeCount(it, countsByLevel[it] ?: 0) }

        val collator = Collator.getInstance(Locale.forLanguageTag("tr"))
        val topProvinces = inPeriod
            .mapNotNull { it.province }
            .groupingBy { it }
            .eachCount()
            .map { (province, count) -> ProvinceCount(province, count) }
            .sortedWith(
                compareByDescending<ProvinceCount> { it.count }
                    .thenComparator { a, b -> collator.compare(a.province, b.province) },
            )
            .take(topProvinceCount)

        return EarthquakeStatistics(
            total = inPeriod.size,
            buckets = buckets,
            magnitudes = magnitudes,
            topProvinces = topProvinces,
            strongest = inPeriod.maxWithOrNull(compareBy<Earthquake> { it.magnitude }.thenBy { it.timeMillis }),
            averagePerBucket = if (buckets.isNotEmpty()) inPeriod.size.toDouble() / buckets.size else 0.0,
            region = home?.let { regionSummary(inPeriod, it, regionRadiusKm) },
        )
    }

    private fun regionSummary(earthquakes: List<Earthquake>, home: HomeLocation, radiusKm: Int): RegionSummary {
        val nearby = earthquakes.mapNotNull { earthquake ->
            val km = Distance.km(home.latitude, home.longitude, earthquake.latitude, earthquake.longitude)
            if (km <= radiusKm) NearbyEarthquake(earthquake, km) else null
        }
        return RegionSummary(
            radiusKm = radiusKm,
            count = nearby.size,
            strongest = nearby.maxWithOrNull(
                compareBy<NearbyEarthquake> { it.earthquake.magnitude }.thenBy { it.earthquake.timeMillis },
            ),
            closest = nearby.minWithOrNull(
                compareBy<NearbyEarthquake> { it.distanceKm }.thenByDescending { it.earthquake.timeMillis },
            ),
        )
    }

    /** Çubukların başlangıçları, eskiden yeniye (saat başları ya da gece yarıları). */
    private fun bucketStarts(nowMillis: Long, period: StatisticsPeriod, zone: ZoneId): List<LocalDateTime> {
        val now = localDateTime(nowMillis, zone)
        val last = if (period.isHourly) now.truncatedTo(ChronoUnit.HOURS) else now.truncatedTo(ChronoUnit.DAYS)
        val unit = if (period.isHourly) ChronoUnit.HOURS else ChronoUnit.DAYS
        return (period.bucketCount - 1 downTo 0).map { last.minus(it.toLong(), unit) }
    }

    private fun localDateTime(epochMillis: Long, zone: ZoneId): LocalDateTime =
        Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDateTime()
}
