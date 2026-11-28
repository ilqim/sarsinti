package com.ilkimeren.sarsinti.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

/**
 * AFAD Deprem API (bağlam 2.1). Anahtar gerekmez.
 *
 * Doğrulananlar (Oturum 02, 28.11.2026):
 * - `deprem.afad.gov.tr/apiv2/...` adresi `servisnet.afad.gov.tr/apigateway/deprem/apiv2/...` adresine
 *   302 ile yönlendiriyor; OkHttp yönlendirmeyi kendisi izler.
 * - `start` / `end` ve yanıttaki `date` **UTC**'dir (biçim: [AfadDateTime]).
 * - `limit` verilmezse aralıktaki tüm kayıtlar döner (7 gün, M≥1 ≈ 250 KB).
 */
interface AfadApi {

    @GET("apiv2/event/filter")
    suspend fun getEvents(
        @Query("start") start: String,
        @Query("end") end: String,
        @Query("minmag") minMagnitude: Double? = null,
        @Query("orderby") orderBy: String = "timedesc",
        @Query("format") format: String = "json",
    ): List<AfadEventDto>

    companion object {
        const val BASE_URL = "https://deprem.afad.gov.tr/"
    }
}
