package com.ilkimeren.sarsinti.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach

/**
 * 17i: telefonun internete gerçekten erişip erişemediğini izler. Bağlantı geri gelince deprem listesi
 * ve Ana Sayfa kendiliğinden yenilenir (hata mesajındaki "bağlantı sağlandığında otomatik olarak
 * yenilenecektir" sözü). Ağın yalnızca bağlanmış olması yetmez; Android internet erişimini doğruladığında
 * (`NET_CAPABILITY_VALIDATED`) çevrimiçi sayılır, yoksa istek ağ hazır olmadan gidip takılabiliyor.
 * Yalnızca `ACCESS_NETWORK_STATE` gerekir (04'ten beri manifest'te).
 */
class NetworkMonitor(context: Context) {

    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    /** İnternet erişimi var mı? İlk değer o anki durum; sonra her değişiklik. */
    val isOnline: Flow<Boolean> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(capabilities.isValidated())
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        trySend(connectivity.getNetworkCapabilities(connectivity.activeNetwork)?.isValidated() == true)
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }
        .distinctUntilChanged()
        .onEach { Log.d(TAG, "İnternet erişimi: $it") }

    private fun NetworkCapabilities.isValidated(): Boolean =
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    private companion object {
        const val TAG = "NetworkMonitor"
    }
}
