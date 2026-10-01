package com.finstream.shared.network

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CleartextLanGuardTest {
    @Test
    fun allowsPrivateAndLoopback() {
        assertTrue(isCleartextHostAllowed("localhost"))
        assertTrue(isCleartextHostAllowed("127.0.0.1"))
        assertTrue(isCleartextHostAllowed("10.0.0.5"))
        assertTrue(isCleartextHostAllowed("172.16.1.1"))
        assertTrue(isCleartextHostAllowed("172.31.255.1"))
        assertTrue(isCleartextHostAllowed("192.168.1.10"))
        assertTrue(isCleartextHostAllowed("169.254.1.1"))
        assertTrue(isCleartextHostAllowed("jellyfin.local"))
    }

    @Test
    fun rejectsPublicHosts() {
        assertFalse(isCleartextHostAllowed("8.8.8.8"))
        assertFalse(isCleartextHostAllowed("1.1.1.1"))
        assertFalse(isCleartextHostAllowed("172.15.0.1"))
        assertFalse(isCleartextHostAllowed("172.32.0.1"))
        assertFalse(isCleartextHostAllowed("example.com"))
        assertFalse(isCleartextHostAllowed(""))
    }
}
