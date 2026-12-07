package app.mycar.platform.install

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress

internal data class PhoneUploadAddress(val address: InetAddress, val prefixLength: Int) {
    fun contains(peer: InetAddress): Boolean {
        val local = address.address
        val remote = peer.address
        if (local.size != remote.size) return false
        val wholeBytes = prefixLength / 8
        if ((0 until wholeBytes).any { local[it] != remote[it] }) return false
        val bits = prefixLength % 8
        return bits == 0 || ((local[wholeBytes].toInt() xor remote[wholeBytes].toInt()) and (0xff shl (8 - bits))) == 0
    }

    companion object {
        suspend fun find(context: Context): PhoneUploadAddress {
            val manager = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
            val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
            return withTimeoutOrNull(4_000) {
                callbackFlow {
                    val callback = object : ConnectivityManager.NetworkCallback() {
                        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
                            val addresses = properties.linkAddresses.filter {
                                !it.address.isAnyLocalAddress && !it.address.isLoopbackAddress &&
                                    !it.address.isLinkLocalAddress && !it.address.isMulticastAddress && it.prefixLength > 0
                            }
                            val match = addresses.firstOrNull { it.address is Inet4Address } ?: addresses.firstOrNull()
                            if (match != null) trySend(PhoneUploadAddress(match.address, match.prefixLength))
                        }
                    }
                    manager.registerNetworkCallback(request, callback)
                    awaitClose { manager.unregisterNetworkCallback(callback) }
                }.first()
            } ?: throw IOException("Connect Saqr and the phone to the same Wi-Fi network first.")
        }
    }
}
