package com.finstream.shared.network

import java.io.File

/**
 * Optional app-private cache root for OkHttp (set from Application.onCreate).
 * Falls back to java.io.tmpdir when unset (tests / early init).
 */
object AndroidHttpDiskCache {
    @Volatile
    var rootDirectory: File? = null

    fun resolve(): File {
        val configured = rootDirectory
        if (configured != null) {
            if (!configured.exists()) configured.mkdirs()
            return configured
        }
        return File(System.getProperty("java.io.tmpdir"), "finstream_okhttp_cache").also {
            if (!it.exists()) it.mkdirs()
        }
    }
}
