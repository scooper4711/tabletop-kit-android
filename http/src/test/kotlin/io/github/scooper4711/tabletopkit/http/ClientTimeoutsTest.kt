package io.github.scooper4711.tabletopkit.http

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class ClientTimeoutsTest {
    @Test
    fun theServerMaySayNothingForThirtySecondsUnlessTheAppSaysOtherwise() {
        val timeouts = ClientTimeouts()
        assertEquals(Duration.ofSeconds(30), timeouts.silence)
        assertEquals(Duration.ofSeconds(20), timeouts.connect)
        assertEquals(Duration.ofMinutes(5), timeouts.call)
        val longer = ClientTimeouts(silence = Duration.ofSeconds(180), call = Duration.ofMinutes(20))
        assertEquals(Duration.ofSeconds(180), longer.silence)
        assertEquals(Duration.ofMinutes(20), longer.call)
    }

    @Test
    fun aTimeoutThatNeverEndsIsRefused() {
        assertFailsWith<IllegalArgumentException> { ClientTimeouts(silence = Duration.ZERO) }
        assertFailsWith<IllegalArgumentException> { ClientTimeouts(connect = Duration.ofSeconds(-1)) }
        assertFailsWith<IllegalArgumentException> { ClientTimeouts(call = Duration.ZERO) }
    }

    @Test
    fun aClientMadeWithoutSettingsAllowsNoCleartext() = assertFalse(ClientSettings().allowsCleartext)
}
