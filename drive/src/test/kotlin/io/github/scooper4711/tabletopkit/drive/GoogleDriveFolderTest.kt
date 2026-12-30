package io.github.scooper4711.tabletopkit.drive

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/** The folder against a made-up Drive. The limits and the redirects are tested in `http`, on a local server. */
class GoogleDriveFolderTest {
    private val drive = MadeUpDrive()
    private val folder = drive.folder()

    private suspend fun code(call: suspend () -> Unit): DriveError.Code = assertFailsWith<DriveError> { call() }.code

    @Test
    fun whatIsAddedIsListedAndRead() = runTest {
        val bytes = ByteArray(1_000) { it.toByte() } + "\r\n--kit-\r\n".toByteArray()
        val added = folder.add("fg-lore-1.json.gz", bytes)
        assertEquals(DriveList(listOf(added), isWhole = true), folder.list())
        assertContentEquals(bytes, folder.read(added, maximumBytes = 2_000))
        assertEquals("1001", folder.owner())
    }

    @Test
    fun twoFilesCanHaveOneName() = runTest {
        val files = listOf(folder.add("a", byteArrayOf(1)), folder.add("a", byteArrayOf(2)))
        folder.add("b", byteArrayOf(3))
        folder.add("A", byteArrayOf(4))
        assertEquals(files, folder.named("a"))
        folder.remove(files.first())
        assertEquals(files.drop(1), folder.named("a"))
        assertEquals(emptyList(), folder.named("c"))
    }

    @Test
    fun aNameCanHoldAnything() = runTest {
        for (name in listOf("quinn's paper\\essay", "a&b=c+d %20", "Caf\u00E9 \"x\"", "' or name = 'b")) {
            assertEquals(listOf(folder.add(name, byteArrayOf(1))), folder.named(name), name)
        }
    }

    @Test
    fun aLongListComesInPages() = runTest {
        drive.filesOnAPage = 2
        val folder = drive.folderInUse()
        val files = (1..5).map { drive.put("file $it") }
        assertEquals(DriveList(files, isWhole = true), folder.list())
        assertEquals(3, drive.calls.size)
    }

    @Test
    fun aListThatBreaksOffIsNoList() = runTest {
        drive.filesOnAPage = 2
        repeat(5) { drive.put("file $it") }
        val steady = object : DriveTokens {
            override suspend fun current(): String {
                if (drive.calls.size == 2) drive.troubles += List(5) { MadeUpDrive.Trouble.LostBefore }
                return "sample-token"
            }

            override suspend fun replacing(refused: String) = refused
        }
        assertEquals(DriveError.Code.Unreachable, code { drive.folder(steady).list() })
    }

    @Test
    fun aListHasAMost() = runTest {
        repeat(10_001) { drive.put("file $it") }
        val list = folder.list()
        assertEquals(10_000, list.files.size)
        assertFalse(list.isWhole)
        drive.empty()
        repeat(10_000) { drive.put("file $it") }
        assertTrue(folder.list().isWhole)
    }

    @Test
    fun pagesWithoutAnEndAreNoList() = runTest {
        drive.filesOnAPage = 1
        repeat(101) { drive.put("file $it") }
        val folder = drive.folderInUse()
        assertEquals(DriveError.Code.Unreadable, code { folder.list() })
        assertEquals(100, drive.calls.size)
    }

    @Test
    fun aFullDriveIsReadButNotWritten() = runTest {
        drive.room = 10
        val folder = drive.folderInUse()
        val small = folder.add("small", ByteArray(8))
        assertEquals(DriveError.Code.Full, code { folder.add("more", ByteArray(8)) })
        assertEquals(2, drive.calls.size)
        assertEquals(8, folder.read(small, 10).size)
        assertEquals(listOf("small"), drive.names)
    }

    @Test
    fun aFileHasAMostBothWays() = runTest {
        val file = drive.put("long", ByteArray(11))
        assertEquals(DriveError.Code.TooLarge, code { folder.read(file, maximumBytes = 10) })
        assertEquals(11, folder.read(file, maximumBytes = 11).size)
        val huge = drive.put("huge", ByteArray(100_000))
        assertEquals(DriveError.Code.TooLarge, code { folder.read(huge, maximumBytes = 99_999) })
        val calls = drive.calls.size
        assertEquals(DriveError.Code.TooLarge, code { folder.add("a", ByteArray(DriveFolder.MAXIMUM_BYTES + 1)) })
        assertEquals(calls, drive.calls.size)
        assertEquals(DriveFolder.MAXIMUM_BYTES, folder.read(folder.add("a", ByteArray(4_990_000)), 5_000_000).size)
    }

    @Test
    fun aFileThatIsGone() = runTest {
        val file = drive.put("a")
        assertTrue(folder.has(file))
        drive.empty()
        assertFalse(folder.has(file))
        assertEquals(DriveError.Code.NotThere, code { folder.read(file, 10) })
        folder.remove(file)
    }

    @Test
    fun anIdNeverLeadsElsewhere() = runTest {
        for (id in listOf("..", ".", "", "a/b", "a?b", "%2E%2E", "trash", "generateIds")) {
            val file = DriveFile(id, "a")
            assertEquals(DriveError.Code.Unreadable, code { folder.remove(file) }, id)
            assertEquals(DriveError.Code.Unreadable, code { folder.read(file, 10) }, id)
            assertEquals(DriveError.Code.Unreadable, code { folder.has(file) }, id)
        }
        assertEquals(emptyList(), drive.calls)
    }

    @Test
    fun aRemovalWhoseAnswerIsLostIsDone() = runTest {
        val file = drive.put("a")
        val folder = drive.folderInUse()
        drive.troubles += MadeUpDrive.Trouble.LostAfter
        folder.remove(file)
        assertEquals(emptyList(), drive.names)
    }

    @Test
    fun anAdditionWhoseAnswerIsLostIsThereTwice() = runTest {
        val folder = drive.folderInUse()
        drive.troubles += MadeUpDrive.Trouble.LostAfter
        folder.add("a", byteArrayOf(1))
        assertEquals(listOf("a", "a"), drive.names)
    }
}
