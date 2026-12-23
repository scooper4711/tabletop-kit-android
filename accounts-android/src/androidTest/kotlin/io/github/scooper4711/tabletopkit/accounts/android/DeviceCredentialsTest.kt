package io.github.scooper4711.tabletopkit.accounts.android

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.scooper4711.tabletopkit.accounts.AccountPurpose
import io.github.scooper4711.tabletopkit.accounts.Credentials
import java.io.File
import java.security.KeyStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The credential store with a real key in the Android Keystore, under an alias and in a folder of the test's own, so
 * an app's own account is never touched.
 */
@RunWith(AndroidJUnit4::class)
class DeviceCredentialsTest {
    private val folder = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "credentials-test")
    private val file = File(folder, "account.sealed")
    private val account = Credentials(email = "player@example.com", password = "sample-password")

    @After
    fun removeTheFileAndTheKey() {
        folder.deleteRecursively()
        val keys = keyStore()
        if (keys.containsAlias(ALIAS)) keys.deleteEntry(ALIAS)
    }

    @Test
    fun aNewStoreOnTheSameFolderLoadsTheSavedAccount() {
        store().save(account)
        assertEquals(account, store().load())
    }

    @Test
    fun theFileHoldsNeitherTheEmailNorThePassword() {
        store().save(account)
        val bytes = file.readBytes()
        assertFalse(contains(bytes, account.email.toByteArray(Charsets.UTF_8)))
        assertFalse(contains(bytes, account.password.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun deletingForgetsTheAccountAndTheKey() {
        val store = store()
        store.save(account)
        assertTrue(keyStore().containsAlias(ALIAS))
        store.delete()
        assertNull(store().load())
        assertFalse(keyStore().containsAlias(ALIAS))
    }

    @Test
    fun aKeyRemovedBehindTheStoresBackLoadsNothingAndANewSaveLoadsAgain() {
        store().save(account)
        keyStore().deleteEntry(ALIAS)
        assertTrue(file.exists())
        val store = store()
        assertNull(store.load())
        store.save(account)
        assertEquals(account, store().load())
    }

    private fun store() = DeviceCredentials.store(file, ALIAS, PURPOSE)

    private fun keyStore(): KeyStore = KeyStore.getInstance(KeystoreCredentialKey.PROVIDER).apply { load(null) }

    private fun contains(bytes: ByteArray, part: ByteArray): Boolean =
        (0..bytes.size - part.size).any { start -> part.indices.all { bytes[start + it] == part[it] } }

    private companion object {
        const val ALIAS = "test-tabletop-kit.credentials"
        val PURPOSE = AccountPurpose("tabletop-kit test: example.org account", "the example.org password")
    }
}
