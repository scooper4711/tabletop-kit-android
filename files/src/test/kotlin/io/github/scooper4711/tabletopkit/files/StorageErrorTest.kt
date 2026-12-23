package io.github.scooper4711.tabletopkit.files

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class SampleError(operation: String, failure: String) : StorageError(operation, failure)

private class OtherError(operation: String, failure: String) : StorageError(operation, failure)

/** A failed save or load says what was being done and why it failed, and nothing of the exception behind it. */
class StorageErrorTest {
    @Test
    fun theMessageIsTheOperationAndTheFailure() {
        val error = SampleError("Saving your settings", "the file can't be written (AccessDeniedException)")
        assertEquals("Saving your settings failed: the file can't be written (AccessDeniedException)", error.message)
        assertNull(error.cause)
    }

    @Test
    fun itIsNotAnIOExceptionSoItIsNeverTakenForALostConnection() {
        assertFalse(IOException::class.java.isAssignableFrom(StorageError::class.java))
    }

    @Test
    fun errorsOfTheSameOperationAndFailureAreEqual() {
        assertEquals(SampleError("A", "b"), SampleError("A", "b"))
        assertEquals(SampleError("A", "b").hashCode(), SampleError("A", "b").hashCode())
        assertFalse(SampleError("A", "b") == SampleError("A", "c"))
        assertFalse(SampleError("A", "b") == SampleError("B", "b"))
        assertFalse(SampleError("A", "b").equals(OtherError("A", "b")))
        assertFalse(SampleError("A", "b").equals(null))
    }

    @Test
    fun aFailureNamesItsClassNotItsMessage() {
        val message = "/private/path/of/the/user"
        assertEquals(
            "the file can't be read (IOException)",
            StorageError.describe("the file can't be read", IOException(message))
        )
        val anonymous = object : Exception(message) {}
        assertTrue(StorageError.describe("it failed", anonymous).startsWith("it failed ("))
        assertFalse(StorageError.describe("it failed", anonymous).contains(message))
    }
}
