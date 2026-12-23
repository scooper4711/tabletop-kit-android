package io.github.scooper4711.tabletopkit.files

import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** A file is written whole or not at all, and nothing else is left beside it. */
class AtomicFileTest {
    private val folder: File = Files.createTempDirectory("atomic-file").toFile()
    private val file = File(folder, "saved.bin")

    @AfterTest
    fun removeTheFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun theBytesAreWrittenAndNoTemporaryFileIsLeft() {
        AtomicFile.write(file, byteArrayOf(1, 2, 3))
        assertContentEquals(byteArrayOf(1, 2, 3), file.readBytes())
        assertEquals(listOf("saved.bin"), folder.list()?.toList())
    }

    @Test
    fun aLaterWriteReplacesTheWholeFile() {
        AtomicFile.write(file, ByteArray(100) { 1 })
        AtomicFile.write(file, byteArrayOf(2))
        assertContentEquals(byteArrayOf(2), file.readBytes())
        assertEquals(listOf("saved.bin"), folder.list()?.toList())
    }

    @Test
    fun aMissingFolderIsMade() {
        val deeper = File(folder, "a/b/saved.bin")
        AtomicFile.write(deeper, ByteArray(0))
        assertEquals(0, deeper.length())
    }

    @Test
    fun aWriteThatFailsLeavesWhatWasThereAndNoTemporaryFile() {
        // A folder with something in it stands where the file should be, and can't be replaced by one.
        file.mkdirs()
        File(file, "inside").writeBytes(byteArrayOf(1))
        assertFailsWith<IOException> { AtomicFile.write(file, byteArrayOf(2)) }
        assertEquals(listOf("saved.bin"), folder.list()?.toList())
        assertContentEquals(byteArrayOf(1), File(file, "inside").readBytes())
    }
}
