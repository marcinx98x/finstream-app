package com.finstream.shared.testing

/**
 * Loads golden JSON from [tests/contracts/fixtures] (wired as commonTest resources).
 * JVM/Android classloader actuals — both shared targets are JVM-based.
 */
expect fun readContractFixture(relativePath: String): String

object FixtureLoader {
    fun read(relativePath: String): String = readContractFixture(relativePath)
}
