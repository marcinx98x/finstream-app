package com.finstream.shared.network

/**
 * HTTP cleartext is allowed only for loopback and RFC1918 / link-local hosts.
 * Public cleartext destinations are rejected at the client layer.
 */
fun isCleartextHostAllowed(host: String): Boolean {
    val normalized = host.trim().lowercase().removePrefix("[").removeSuffix("]")
    if (normalized.isEmpty()) return false
    if (normalized == "localhost" || normalized == "127.0.0.1" || normalized == "::1" ||
        normalized == "0:0:0:0:0:0:0:1"
    ) {
        return true
    }
    if (normalized.endsWith(".local")) return true

    val ipv4 = parseIpv4(normalized) ?: return false
    val a = ipv4[0]
    val b = ipv4[1]
    return when {
        a == 10 -> true
        a == 172 && b in 16..31 -> true
        a == 192 && b == 168 -> true
        a == 169 && b == 254 -> true
        a == 127 -> true
        else -> false
    }
}

private fun parseIpv4(host: String): IntArray? {
    val parts = host.split('.')
    if (parts.size != 4) return null
    val octets = IntArray(4)
    for (i in 0..3) {
        val value = parts[i].toIntOrNull() ?: return null
        if (value !in 0..255) return null
        octets[i] = value
    }
    return octets
}
