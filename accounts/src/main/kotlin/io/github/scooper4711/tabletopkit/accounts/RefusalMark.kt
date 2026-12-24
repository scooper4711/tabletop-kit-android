package io.github.scooper4711.tabletopkit.accounts

import java.io.File
import java.nio.file.Files

/**
 * Remembers across launches that a site refused the kept password: a yes or a no, and nothing of the account. An app
 * that keeps settings anyway may keep it there; `RefusalFile` is for one that doesn't. Any of the calls may throw a
 * `StorageError`.
 */
interface RefusalMark {
    val isSet: Boolean

    fun set()

    fun clear()
}

/**
 * The mark as an empty file, which is there or isn't. The app passes a file beside its sealed account, in a folder
 * that no backup holds.
 */
class RefusalFile(private val file: File) : RefusalMark {
    override val isSet: Boolean
        get() = file.exists()

    override fun set() = naming("Noting the refused password") {
        if (!file.exists()) Files.createFile(file.toPath())
    }

    override fun clear() = naming("Forgetting the refused password") {
        Files.deleteIfExists(file.toPath())
    }

    /** Doesn't name the file's path. */
    override fun toString(): String = "RefusalFile"

    private fun naming(operation: String, work: () -> Unit) {
        try {
            work()
        } catch (error: Exception) {
            throw CredentialStoreError.of(operation, error)
        }
    }
}
