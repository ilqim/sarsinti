package com.ilkimeren.sarsinti.ui.earthquakes

import com.ilkimeren.sarsinti.data.model.Earthquake

/** Depremler listesi ekranının tüm durumu. */
data class EarthquakesUiState(
    val earthquakes: List<Earthquake> = emptyList(),
    /** Önbellek (Room) ilk kez okundu mu? Okunana kadar ekran "yükleniyor" gösterir. */
    val isCacheLoaded: Boolean = false,
    val isRefreshing: Boolean = false,
    val lastUpdatedMillis: Long? = null,
    /** Son yenileme başarısız olduysa nedeni; başarılı yenilemede temizlenir. */
    val refreshError: RefreshError? = null,
    /** "x dk önce" metinleri için şimdiki zaman; dakikada bir güncellenir. */
    val nowMillis: Long = 0L,
) {
    /** Gösterilecek hiçbir veri yokken ilk yükleme sürüyor: tam ekran yükleniyor göstergesi. */
    val isInitialLoading: Boolean
        get() = !isCacheLoaded || (earthquakes.isEmpty() && lastUpdatedMillis == null && isRefreshing)
}

enum class RefreshError {
    /** İnternet yok ya da AFAD'a ulaşılamadı. */
    NETWORK,

    /** AFAD'dan beklenmeyen bir yanıt geldi. */
    SERVER,
}
