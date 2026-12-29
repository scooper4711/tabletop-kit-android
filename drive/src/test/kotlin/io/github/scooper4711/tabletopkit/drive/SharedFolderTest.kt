package io.github.scooper4711.tabletopkit.drive

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlinx.coroutines.test.runTest

/** Several devices with one folder in a made-up Drive. */
class SharedFolderTest {
    private val drive = MadeUpDrive()
    private val phone = SharedFolder(drive.folder(), "fg")
    private val tablet = SharedFolder(drive.folder(), "fg")

    /** The Drive as a device sees it when another one does something just before its call of that name. */
    private fun interrupted(before: String, action: () -> Unit): DriveFolder {
        val folder = drive.folder()
        var isDone = false
        fun reach(call: String) {
            if (call == before && !isDone) action().also { isDone = true }
        }
        return object : DriveFolder by folder {
            override suspend fun add(name: String, bytes: ByteArray) = folder.also { reach("add") }.add(name, bytes)
            override suspend fun list() = folder.also { reach("list") }.list()
        }
    }

    private fun isReady(known: KnownFolder, opening: Opening) = assertEquals(Opening.Ready(known), opening)

    @Test
    fun theSecondDeviceJoinsTheFirst() = runTest {
        val known = phone.start()
        assertEquals(known, tablet.start())
        assertEquals(listOf(MARK), drive.names)
        isReady(known, phone.open(known))
    }

    @Test
    fun anEmptiedFolderPauses() = runTest {
        val known = phone.start()
        drive.put("fg-lore-1-a")
        drive.empty()
        assertEquals(Opening.Paused(Pause.Emptied), phone.open(known))
        drive.put("fg-lore-1-a")
        assertEquals(Opening.Paused(Pause.Emptied), phone.open(known))
    }

    /** Another device started again: that is for this device's user to decide too. */
    @Test
    fun aNewMarkIsNotTheKnownOne() = runTest {
        val known = phone.start()
        drive.empty()
        val again = tablet.start()
        assertEquals(Opening.Paused(Pause.Emptied), phone.open(known))
        assertEquals(again, phone.start())
        isReady(again, phone.open(again))
    }

    @Test
    fun anotherAccountPauses() = runTest {
        val known = phone.start()
        drive.owner = "2002"
        assertEquals(Opening.Paused(Pause.OtherAccount), phone.open(known))
        drive.empty()
        assertEquals(Opening.Paused(Pause.OtherAccount), phone.open(known))
        assertEquals("2002", phone.start().owner)
    }

    @Test
    fun twoMarksBecomeOneOnEveryDevice() = runTest {
        lateinit var other: DriveFile
        val late = SharedFolder(interrupted("add") { other = drive.put(MARK) }, "fg").start()
        assertEquals(listOf(MARK, MARK), drive.names)
        assertEquals(other.id, late.mark)
        val higher = drive.put(MARK).id
        isReady(late, tablet.open(KnownFolder("1001", higher)))
        isReady(late, phone.open(late))
    }

    /** The lower mark is there, but not the known one: the folder was emptied all the same. */
    @Test
    fun twoMarksWithoutTheKnownOnePause() = runTest {
        drive.put(MARK)
        val known = KnownFolder("1001", drive.put(MARK).id)
        drive.folder().remove(DriveFile(known.mark, MARK))
        assertEquals(Opening.Paused(Pause.Emptied), phone.open(known))
    }

    @Test
    fun aMarkIsKnownBeforeDriveListsIt() = runTest {
        val folder = drive.folder()
        val slow = object : DriveFolder by folder {
            override suspend fun named(name: String) = emptyList<DriveFile>()
        }
        val known = SharedFolder(slow, "fg").start()
        isReady(known, phone.open(known))
    }

    @Test
    fun whatIsInTheMarkMeansNothing() = runTest {
        drive.put(MARK, "not JSON".toByteArray())
        val known = phone.start()
        isReady(known, tablet.open(known))
        assertEquals(listOf(MARK), drive.names)
    }

    @Test
    fun anErrorIsNoPause() = runTest {
        val known = phone.start()
        for (reason in listOf("domainPolicy", "dailyLimitExceeded")) {
            drive.refusal = reason
            assertFailsWith<DriveError> { phone.open(known) }
        }
        drive.refusal = null
        drive.token = null
        assertFailsWith<DriveError> { phone.open(known) }
        assertFailsWith<DriveError> { phone.start() }
        drive.token = "sample-token"
        isReady(known, phone.open(known))
    }

    @Test
    fun aRemovalTakesTheAppsFilesOnlyAndTheMarksFirst() = runTest {
        drive.put("fg-lore-1-a")
        drive.put("ck-notes-1")
        drive.put("fgx")
        val known = phone.start()
        val higher = drive.put(MARK).id
        drive.forgetCalls()
        assertEquals(Removal.Done, phone.remove(known))
        assertEquals(listOf("ck-notes-1", "fgx"), drive.names)
        val removed = drive.calls.filter { it.startsWith("DELETE") }.map { it.substringAfterLast('/') }
        assertEquals(listOf(higher, known.mark, "file-1"), removed)
        assertEquals(Opening.Paused(Pause.Emptied), tablet.open(known))
    }

    @Test
    fun aRemovalThatBrokeOffGoesOn() = runTest {
        val known = phone.start()
        repeat(3) { drive.put("fg-lore-1-$it") }
        val breaking = SharedFolder(interrupted("list") { drive.refusal = "domainPolicy" }, "fg")
        assertFailsWith<DriveError> { breaking.remove(known) }
        assertEquals(3, drive.names.size)
        drive.refusal = null
        assertEquals(Removal.Done, phone.remove(known))
        assertEquals(emptyList(), drive.names)
    }

    @Test
    fun aLateRemovalLeavesANewFolderAlone() = runTest {
        val known = phone.start()
        drive.empty()
        tablet.start()
        drive.put("fg-lore-1-a")
        assertEquals(Removal.Done, phone.remove(known))
        assertEquals(listOf(MARK, "fg-lore-1-a"), drive.names)
    }

    @Test
    fun aRemovalNeverTouchesAnotherAccount() = runTest {
        val known = phone.start()
        drive.put("fg-lore-1-a")
        drive.owner = "2002"
        assertEquals(Removal.OtherAccount, phone.remove(known))
        assertEquals(2, drive.names.size)
    }

    @Test
    fun aRemovalGoesOnUntilTheListIsWhole() = runTest {
        repeat(10_001) { drive.put("fg-lore-1-$it") }
        assertEquals(Removal.Done, phone.remove(phone.start()))
        assertEquals(emptyList(), drive.names)
        repeat(10_001) { drive.put("ck-$it") }
        assertEquals(Removal.Done, phone.remove(phone.start()))
        assertEquals(10_001, drive.names.size)
    }

    @Test
    fun aPrefixIsSmallLettersAndTheAccountStaysUnsaid() = runTest {
        for (prefix in listOf("", "f-", "F")) {
            assertFailsWith<IllegalArgumentException> { SharedFolder(drive.folder(), prefix) }
        }
        assertFalse("1001" in Opening.Ready(phone.start()).toString())
    }

    private companion object {
        const val MARK = "fg-folder-1.json"
    }
}
