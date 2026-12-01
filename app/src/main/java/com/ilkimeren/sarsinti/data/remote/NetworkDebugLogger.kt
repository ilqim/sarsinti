package com.ilkimeren.sarsinti.data.remote

import android.util.Log
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.Protocol
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.security.cert.X509Certificate

/**
 * 17i (yalnızca debug): hangi sunucu adresine bağlanıldığını ve sertifikayı kimin verdiğini Logcat'e
 * yazar (`tag:SarsintiNet`). Sertifika hatasının hangi sunucuda çıktığını görmek için.
 */
class NetworkDebugLogger : EventListener() {

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        Log.d(TAG, "DNS $domainName → ${inetAddressList.joinToString { it.hostAddress.orEmpty() }}")
    }

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        Log.d(TAG, "Bağlanılıyor: ${call.request().url.host} → ${inetSocketAddress.address?.hostAddress}")
    }

    override fun secureConnectEnd(call: Call, handshake: Handshake?) {
        val chain = handshake?.peerCertificates.orEmpty()
            .filterIsInstance<X509Certificate>()
            .joinToString(" ← ") { it.subjectX500Principal.name.substringBefore(",") }
        Log.d(TAG, "TLS tamam: ${call.request().url.host} · zincir: $chain")
    }

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException,
    ) {
        Log.d(TAG, "Bağlantı başarısız: ${call.request().url.host} → ${inetSocketAddress.address?.hostAddress}: ${ioe.message}")
    }

    private companion object {
        const val TAG = "SarsintiNet"
    }
}
