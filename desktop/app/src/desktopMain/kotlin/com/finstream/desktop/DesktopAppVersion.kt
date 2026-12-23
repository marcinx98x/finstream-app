package com.finstream.desktop

import java.io.File

object DesktopAppVersion {
    fun current(): String {
        System.getProperty("jpackage.app-version")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }

        DesktopAppVersion::class.java.getResourceAsStream("/app-version.txt")
            ?.bufferedReader()
            ?.use { it.readText().trim() }
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }

        val candidates = listOf(
            File("msi-build-version.txt"),
            File("desktop/app/msi-build-version.txt"),
        )
        for (file in candidates) {
            val value = file.takeIf { it.isFile }?.readText()?.trim().orEmpty()
            if (value.isNotEmpty()) return value
        }
        return "1.0.1"
    }

    fun isNewer(remote: String, local: String): Boolean =
        compare(remote, local) > 0

    fun compare(left: String, right: String): Int {
        val a = parse(left)
        val b = parse(right)
        for (i in 0 until 3) {
            val delta = a[i] - b[i]
            if (delta != 0) return delta
        }
        return 0
    }

    private fun parse(version: String): IntArray {
        val parts = version.trim().split('.')
        return IntArray(3) { index ->
            parts.getOrNull(index)?.toIntOrNull() ?: 0
        }
    }
}
