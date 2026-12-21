package com.techfox.pixelinstaller.presentation.sync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import java.net.Inet4Address
import java.util.concurrent.Executor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

/**
 * Discovered TV on the local network.
 * @param name   Human-readable name (e.g. "MiTV 4K")
 * @param host   IP address (e.g. "192.168.1.128")
 * @param port   HTTP server port (e.g. 8787)
 * @param token  Authentication token broadcasted by TV
 * @param ipCode 4-letter short IP mnemonic code
 */
data class DiscoveredTv(
    val name: String,
    val host: String,
    val port: Int,
    val token: String = "",
    val ipCode: String = "",
)

/**
 * Uses Android NSD (Network Service Discovery / mDNS) to find TVs running
 * Pixel Installer receiver on the local network.
 */
object TvDiscovery {

    private const val TAG = "TvDiscovery"
    private const val SERVICE_TYPE = "_uinstaller._tcp."

    fun discover(context: Context): Flow<List<DiscoveredTv>> = callbackFlow {
        val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val found = mutableMapOf<String, DiscoveredTv>()
        val resolveQueue = Channel<NsdServiceInfo>(Channel.UNLIMITED)

        var isResolving = false

        fun handleResolved(si: NsdServiceInfo, host: String?) {
            if (host != null) {
                val token = runCatching {
                    si.attributes?.get("token")?.let { String(it, Charsets.UTF_8) }
                }.getOrNull().orEmpty()

                val ipCode = runCatching {
                    si.attributes?.get("ipcode")?.let { String(it, Charsets.UTF_8) }
                }.getOrNull().orEmpty()

                val tv = DiscoveredTv(
                    name = si.serviceName
                        .removePrefix("UIns-")
                        .replace("_", " "),
                    host = host,
                    port = si.port,
                    token = token,
                    ipCode = ipCode,
                )
                found[si.serviceName] = tv
                trySend(found.values.toList())
            }
        }

        // API 34+: resolveService / NsdServiceInfo.host are deprecated in favor of
        // registerServiceInfoCallback + hostAddresses; kept as the below-34 fallback.
        @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        fun resolveServiceModern(serviceInfo: NsdServiceInfo, onDone: () -> Unit) {
            val callback = object : NsdManager.ServiceInfoCallback {
                private var finished = false

                private fun finish() {
                    if (finished) return
                    finished = true
                    runCatching { nsdManager.unregisterServiceInfoCallback(this) }
                    onDone()
                }

                override fun onServiceUpdated(si: NsdServiceInfo) {
                    // Prefer IPv4: DiscoveredTv.host is later used as "host:port",
                    // which cannot represent a bare IPv6 literal.
                    val host = si.hostAddresses
                        .firstOrNull { it is Inet4Address }
                        ?: si.hostAddresses.firstOrNull()
                    handleResolved(si, host?.hostAddress)
                    finish()
                }

                override fun onServiceLost() {
                    Log.w(TAG, "NSD resolve lost for ${serviceInfo.serviceName}")
                    finish()
                }

                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                    Log.w(TAG, "NSD resolve failed for ${serviceInfo.serviceName}: $errorCode")
                    finish()
                }

                override fun onServiceInfoCallbackUnregistered() = Unit
            }
            nsdManager.registerServiceInfoCallback(
                serviceInfo,
                Executor { it.run() },
                callback,
            )
        }

        @Suppress("DEPRECATION") // resolveService / NsdServiceInfo.host: below-API-34 fallback.
        fun resolveServiceLegacy(serviceInfo: NsdServiceInfo, onDone: () -> Unit) {
            nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) {
                    Log.w(TAG, "NSD resolve failed for ${si.serviceName}: $errorCode")
                    onDone()
                }

                override fun onServiceResolved(si: NsdServiceInfo) {
                    handleResolved(si, si.host?.hostAddress)
                    onDone()
                }
            })
        }

        fun processNextResolve() {
            if (isResolving) return
            val next = resolveQueue.tryReceive().getOrNull() ?: return
            isResolving = true

            fun onResolveDone() {
                isResolving = false
                processNextResolve()
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                resolveServiceModern(next, ::onResolveDone)
            } else {
                resolveServiceLegacy(next, ::onResolveDone)
            }
        }

        val discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {
                Log.d(TAG, "NSD discovery started for $serviceType")
            }

            override fun onDiscoveryStopped(serviceType: String) {
                Log.d(TAG, "NSD discovery stopped for $serviceType")
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "NSD found: ${serviceInfo.serviceName}")
                resolveQueue.trySend(serviceInfo)
                processNextResolve()
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                Log.d(TAG, "NSD lost: ${serviceInfo.serviceName}")
                found.remove(serviceInfo.serviceName)
                trySend(found.values.toList())
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.e(TAG, "NSD start failed: $errorCode")
                close()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                Log.w(TAG, "NSD stop failed: $errorCode")
            }
        }

        nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)

        awaitClose {
            Log.d(TAG, "Stopping NSD discovery")
            runCatching { nsdManager.stopServiceDiscovery(discoveryListener) }
            resolveQueue.close()
        }
    }
}
