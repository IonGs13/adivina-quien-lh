package com.jugador.adivinaquien.network

import java.net.Inet4Address
import java.net.NetworkInterface

// Direcciones de este teléfono para compartir la sala:
// la de VPN (por ejemplo la 100.x de Tailscale) sirve para
// entrar desde otra red, y la de WiFi para la misma red.
data class RoomAddresses(
    val vpnAddress: String? = null,
    val wifiAddress: String? = null
)

// Revisa las interfaces de red del teléfono y separa la
// dirección de VPN de la de WiFi local. Cualquiera puede
// faltar si esa red no está activa.
fun roomAddresses(): RoomAddresses {
    var vpn: String? = null
    var wifi: String? = null
    try {
        val interfaces = NetworkInterface.getNetworkInterfaces()
        while (interfaces.hasMoreElements()) {
            val networkInterface = interfaces.nextElement()
            if (!networkInterface.isUp || networkInterface.isLoopback) {
                continue
            }
            val addresses = networkInterface.inetAddresses
            while (addresses.hasMoreElements()) {
                val address = addresses.nextElement()
                if (address !is Inet4Address || address.isLoopbackAddress) {
                    continue
                }
                val ip = address.hostAddress ?: continue
                val name = networkInterface.name.lowercase()
                if (isVpnAddress(ip) || name.startsWith("tun")) {
                    if (vpn == null) vpn = ip
                } else if (wifi == null) {
                    wifi = ip
                }
            }
        }
    } catch (e: Exception) {
        // Sin direcciones que mostrar; la sala sigue por WiFi.
    }
    return RoomAddresses(vpnAddress = vpn, wifiAddress = wifi)
}

// Tailscale usa el rango 100.64.x.x a 100.127.x.x.
internal fun isVpnAddress(ip: String): Boolean {
    val parts = ip.split(".")
    if (parts.size != 4) return false
    val first = parts[0].toIntOrNull() ?: return false
    val second = parts[1].toIntOrNull() ?: return false
    return first == 100 && second in 64..127
}
