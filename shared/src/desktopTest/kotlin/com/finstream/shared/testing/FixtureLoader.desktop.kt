package com.finstream.shared.testing

actual fun readContractFixture(relativePath: String): String {
    val normalized = relativePath.trimStart('/')
    val stream = Thread.currentThread().contextClassLoader.getResourceAsStream(normalized)
        ?: FixtureLoader::class.java.getResourceAsStream("/$normalized")
        ?: error("Missing contract fixture resource: $normalized")
    return stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
}
