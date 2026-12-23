package io.github.scooper4711.tabletopkit.accounts

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class AccountPurposeTest {
    @Test
    fun theTextIsSealedInWithAZeroByteAfterIt() =
        assertContentEquals(byteArrayOf(0x61, 0x3a, 0x20, 0x62, 0), AccountPurpose("a: b", "it").sealedBytes)

    /** Another letter would become a question mark, and two purposes one; a zero byte is the kit's to add. */
    @Test
    fun aTextThatIsNotPlainAsciiIsRefused() {
        for (text in listOf("", "caf\u00E9 account", "account\u0000", "two\nlines", "\u007F")) {
            assertFailsWith<IllegalArgumentException>("a purpose of ${text.length}") { AccountPurpose(text, "it") }
        }
    }
}
