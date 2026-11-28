package com.ilkimeren.sarsinti.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ilkimeren.sarsinti.data.model.Earthquake

/**
 * Önbellekteki deprem kaydı (bağlam 4.4).
 * AFAD büyüklüğü sonradan revize edebildiği için [eventId] birincil anahtar; yazma işlemi upsert.
 */
@Entity(
    tableName = "earthquakes",
    indices = [Index("dateUtc")],
)
data class EarthquakeEntity(
    @PrimaryKey val eventId: String,
    /** Deprem zamanı, epoch milisaniye (UTC). */
    val dateUtc: Long,
    val latitude: Double,
    val longitude: Double,
    val depthKm: Double,
    val magnitude: Double,
    /** Büyüklük türü: ML, Mw vb. */
    val magnitudeType: String,
    val location: String,
    val province: String?,
    val district: String?,
)

fun EarthquakeEntity.toModel(): Earthquake = Earthquake(
    eventId = eventId,
    timeMillis = dateUtc,
    latitude = latitude,
    longitude = longitude,
    depthKm = depthKm,
    magnitude = magnitude,
    magnitudeType = magnitudeType,
    location = location,
    province = province,
    district = district,
)
