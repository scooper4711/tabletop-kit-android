package io.github.scooper4711.tabletopkit.accounts.android

import io.github.scooper4711.tabletopkit.accounts.AccountPurpose
import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What can be said without a Keystore, which this machine has none of: `DeviceCredentialsTest` needs a device. */
class KeystoreCredentialKeyTest {
    private val folder: File = Files.createTempDirectory("credentials").toFile()

    @AfterTest
    fun removeTheFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun theKeyDoesNotShowItsAlias() = assertEquals("KeystoreCredentialKey", KeystoreCredentialKey("alias").toString())

    @Test
    fun makingTheStoreWritesNothingAndShowsNoPath() {
        val purpose = AccountPurpose("org.example.app: example.org account", "the example.org password")
        val store = DeviceCredentials.store(File(folder, "account.sealed"), "alias", purpose)
        assertEquals("SealedCredentialFile", store.toString())
        assertEquals(0, folder.list()?.size)
    }
}
