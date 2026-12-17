package com.jugador.adivinaquien.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo

// Una sala encontrada en la red WiFi.
data class DiscoveredRoom(
    val serviceName: String,
    val hostName: String,
    val host: String,
    val port: Int
)

// Descubrimiento automático de salas en la misma WiFi,
// sin escribir direcciones IP. El anfitrión anuncia su sala
// y los demás teléfonos la encuentran solos.
class NsdHelper(context: Context) {

    private val nsdManager =
        context.getSystemService(Context.NSD_SERVICE) as NsdManager

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    companion object {
        const val SERVICE_TYPE = "_adivinaquien._tcp"
        private const val NAME_PREFIX = "AdivinaQuien-"
    }

    // El anfitrión anuncia su sala en la red.
    fun registerRoom(hostName: String, port: Int) {
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = NAME_PREFIX + hostName
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
        }
        registrationListener = listener
        nsdManager.registerService(
            serviceInfo,
            NsdManager.PROTOCOL_DNS_SD,
            listener
        )
    }

    fun unregisterRoom() {
        registrationListener?.let {
            try {
                nsdManager.unregisterService(it)
            } catch (e: Exception) {
                // Ya no estaba registrada.
            }
        }
        registrationListener = null
    }

    // Busca salas anunciadas y avisa cada una que encuentra,
    // ya con su dirección y puerto listos para conectar.
    fun discoverRooms(onRoomFound: (DiscoveredRoom) -> Unit) {
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceType.contains(SERVICE_TYPE)) {
                    resolve(serviceInfo, onRoomFound)
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
        }
        discoveryListener = listener
        nsdManager.discoverServices(
            SERVICE_TYPE,
            NsdManager.PROTOCOL_DNS_SD,
            listener
        )
    }

    private fun resolve(
        serviceInfo: NsdServiceInfo,
        onRoomFound: (DiscoveredRoom) -> Unit
    ) {
        nsdManager.resolveService(
            serviceInfo,
            object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val host = info.host?.hostAddress ?: return
                    onRoomFound(
                        DiscoveredRoom(
                            serviceName = info.serviceName,
                            hostName = info.serviceName.removePrefix(NAME_PREFIX),
                            host = host,
                            port = info.port
                        )
                    )
                }
            }
        )
    }

    fun stopDiscovery() {
        discoveryListener?.let {
            try {
                nsdManager.stopServiceDiscovery(it)
            } catch (e: Exception) {
                // Ya estaba detenida.
            }
        }
        discoveryListener = null
    }
}
