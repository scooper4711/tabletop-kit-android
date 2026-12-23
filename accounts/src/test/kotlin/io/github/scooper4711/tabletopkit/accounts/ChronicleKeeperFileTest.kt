package io.github.scooper4711.tabletopkit.accounts

import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A file Chronicle Keeper for Android sealed before this code moved here still opens, so its users stay signed in. The
 * bytes were made once by that app's own code (its commit 03c7f3e), with the made-up account and the key below: never
 * make them again with the kit's code, which would only prove that the kit agrees with itself.
 *
 * The key is a software one, handed in through `CredentialKey`. The Android Keystore itself isn't tested here: that
 * needs a device (`DeviceCredentialsTest` in `accounts-android`).
 */
class ChronicleKeeperFileTest {
    private val place = CredentialFolder()

    @AfterTest
    fun removeTheFolder() = place.close()

    @Test
    fun aFileSealedByChronicleKeeperOpensWithItsPurpose() {
        place.file.writeBytes(SEALED)
        assertEquals(SAMPLE_ACCOUNT, SealedCredentialFile(place.file, FixedKey, CHRONICLE_KEEPER).load())
    }

    @Test
    fun itOpensForNoOtherPurpose() {
        place.file.writeBytes(SEALED)
        assertNull(place.store(FixedKey).load())
    }

    /** The bytes 0 to 31. */
    private object FixedKey : CredentialKey {
        override fun key(): SecretKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")

        override fun forget() = Unit
    }

    private companion object {
        val CHRONICLE_KEEPER =
            AccountPurpose("io.github.scooper4711.chroniclekeeper: paizo.com account", "the paizo.com password")

        private const val SEALED_HEX =
            "010c7e7d51f059b23412205e8d8ba244cbf575aaac25bcfe4ea69b4f189a1feafaea574c" +
            "b0e94dd2627c3786bfa4a359cd43f9b6efc99a28f8570c7cd7724d7fa26754eab27ae3"

        val SEALED = SEALED_HEX.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
