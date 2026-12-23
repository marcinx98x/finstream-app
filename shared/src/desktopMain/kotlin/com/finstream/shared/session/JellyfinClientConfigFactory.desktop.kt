package com.finstream.shared.session

import java.net.InetAddress

fun jellyfinClientConfigForDesktop(clientVersion: String = "1.0.0"): JellyfinClientConfig {
    val hostname = runCatching { InetAddress.getLocalHost().hostName }.getOrDefault("Desktop")
    return JellyfinClientConfig(
        clientName = "FinStream Desktop",
        deviceName = hostname,
        clientVersion = clientVersion,
    )
}
