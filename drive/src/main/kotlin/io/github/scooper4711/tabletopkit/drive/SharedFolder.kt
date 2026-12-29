package io.github.scooper4711.tabletopkit.drive

/** The folder as this device knew it last. The app keeps it on the device, and in no backup. */
data class KnownFolder(val owner: String, val mark: String) {
    /** The account's number stays out of a log. */
    override fun toString(): String = "KnownFolder"
}

/** Whether the folder is the one this device knew. */
sealed interface Opening {
    /** It is. The app keeps `known` from now on: it can differ from what it gave. */
    data class Ready(val known: KnownFolder) : Opening

    /** It isn't, and only the user can say what now. Until then nothing is sent, fetched or removed. */
    data class Paused(val why: Pause) : Opening
}

/** Why an app waits for the user. **None of these ever means that something is deleted on the device.** */
enum class Pause {
    /** The folder is another account's than before. */
    OtherAccount,

    /** Somebody emptied the folder, or removed its files on another device. */
    Emptied
}

/** How a removal ended. A `DriveError` means that it isn't done, and the app goes on with it later. */
enum class Removal {
    Done,

    /** Nothing was removed: the folder is another account's, and its files aren't this device's to remove. */
    OtherAccount
}

/**
 * One folder that several devices share, and the mark in it that tells whether it is still the same one.
 *
 * The mark is a file. Every device remembers its ID, which Drive gives and which no other file ever gets; what is in
 * the file means nothing. When the mark is gone, the folder was emptied, whatever else lies in it now. When two devices
 * start at the same moment there are two marks, and all devices settle on the one with the lower ID.
 *
 * A device calls `start` when the user turns sync on or chooses to go on after a pause, and `open` before every sync.
 * An app that can't read its own note of the folder must wait for the user too, as for a `Pause`, and never `start` by
 * itself. A `DriveError` from any of these is no pause: the app asks again at the next occasion.
 *
 * @param prefix what the names of all of the app's files start with, such as "fg": other files are never touched
 */
class SharedFolder(private val folder: DriveFolder, prefix: String) {
    private val ours = "$prefix-"
    private val markName = "${ours}folder-1.json"

    init {
        require(prefix.isNotEmpty() && prefix.all { it in 'a'..'z' }) { "A prefix is made of small letters" }
    }

    /** Joins the folder of the account the user has chosen, or marks a new one. */
    suspend fun start(): KnownFolder {
        val owner = folder.owner()
        val marks = marks().ifEmpty {
            // Another device may have done the same meanwhile, and Drive's list may not have ours yet.
            val added = folder.add(markName, "{}".toByteArray()).id
            marks() + added
        }
        return KnownFolder(owner, marks.min())
    }

    /** Whether the folder is still the one that is `known`. */
    suspend fun open(known: KnownFolder): Opening {
        if (folder.owner() != known.owner) return Opening.Paused(Pause.OtherAccount)
        val marks = marks()
        if (known.mark !in marks) return Opening.Paused(Pause.Emptied)
        return Opening.Ready(known.copy(mark = marks.min()))
    }

    /**
     * Removes all of the app's files. The marks go first, so that a device that syncs meanwhile pauses instead of
     * sending its files again. It can be called again after an error, also much later: when another device has
     * started a new folder by then, that one is left alone.
     */
    suspend fun remove(known: KnownFolder): Removal {
        if (folder.owner() != known.owner) return Removal.OtherAccount
        do {
            val marks = marks()
            if (marks.isNotEmpty() && known.mark !in marks) return Removal.Done
            // The known mark goes last: while it is there, a removal that broke off can tell that it isn't done.
            for (mark in marks.sortedBy { it == known.mark }) folder.remove(DriveFile(mark, markName))
            val list = folder.list()
            val files = list.files.filter { it.name.startsWith(ours) && it.name != markName }
            for (file in files) folder.remove(file)
        } while (!list.isWhole && files.isNotEmpty())
        return Removal.Done
    }

    private suspend fun marks(): List<String> = folder.named(markName).map { it.id }
}
