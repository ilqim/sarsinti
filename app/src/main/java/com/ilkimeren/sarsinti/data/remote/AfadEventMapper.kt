package com.ilkimeren.sarsinti.data.remote

import com.ilkimeren.sarsinti.data.local.EarthquakeEntity

/**
 * DTO → Room kaydı. Zorunlu alanlardan biri (kimlik, tarih, konum, derinlik, büyüklük)
 * okunamazsa kayıt atlanır (`null`); tek bozuk kayıt tüm listeyi bozmaz.
 */
fun AfadEventDto.toEntityOrNull(): EarthquakeEntity? {
    val id = eventId.trim().takeIf { it.isNotEmpty() } ?: return null
    return EarthquakeEntity(
        eventId = id,
        dateUtc = AfadDateTime.parseUtc(date) ?: return null,
        latitude = latitude.parseFiniteDouble() ?: return null,
        longitude = longitude.parseFiniteDouble() ?: return null,
        depthKm = depth.parseFiniteDouble() ?: return null,
        magnitude = magnitude.parseFiniteDouble() ?: return null,
        magnitudeType = type?.trim().orEmpty(),
        location = location?.trim().orEmpty(),
        province = province?.trim()?.takeIf { it.isNotEmpty() },
        district = district?.trim()?.takeIf { it.isNotEmpty() },
    )
}

private fun String.parseFiniteDouble(): Double? = trim().toDoubleOrNull()?.takeIf { it.isFinite() }
