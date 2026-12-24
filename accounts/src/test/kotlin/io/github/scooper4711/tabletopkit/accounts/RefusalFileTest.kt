package io.github.scooper4711.tabletopkit.accounts

import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RefusalFileTest {
    private val folder = CredentialFolder()
    private val file = File(folder.folder, "account.refused")

    @AfterTest
    fun removeTheFolder() = folder.close()

    @Test
    fun `the mark is an empty file that outlives its maker`() {
        val mark = RefusalFile(file)
        assertFalse(mark.isSet)
        repeat(2) { mark.set() }
        assertTrue(RefusalFile(file).isSet)
        assertEquals(0L, file.length())
        repeat(2) { mark.clear() }
        assertFalse(RefusalFile(file).isSet)
        assertFalse(file.exists())
    }

    @Test
    fun `a failure names the operation and not the path`() {
        val mark = RefusalFile(File(folder.folder, "missing/account.refused"))
        val failure = assertFailsWith<CredentialStoreError> { mark.set() }
        assertEquals("Noting the refused password failed: NoSuchFileException", failure.message)
        assertEquals("RefusalFile", mark.toString())
    }
}
