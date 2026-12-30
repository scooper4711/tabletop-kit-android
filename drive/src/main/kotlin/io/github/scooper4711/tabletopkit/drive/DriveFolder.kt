package io.github.scooper4711.tabletopkit.drive

/**
 * The app's own hidden folder in the user's Google Drive. Google keeps it out of the user's sight and out of other
 * apps' reach, and its files can't be shared.
 *
 * Two files can have one name: Drive tells files apart by their ID. Every call throws a `DriveError` when it fails.
 */
interface DriveFolder {
    /**
     * Whose Drive this is: Google's number for the account. It names no one, but it stays on the device. It is the same
     * for as long as this folder is used.
     */
    suspend fun owner(): String

    /** The folder's files. A list that broke off on the way is an error, never a short list. */
    suspend fun list(): DriveList

    /** The files with exactly this name, 10,000 at the most. */
    suspend fun named(name: String): List<DriveFile>

    /** Whether this very file is still there: asked of the file itself, since a list may lag behind. */
    suspend fun has(file: DriveFile): Boolean

    /** A file's bytes, `maximumBytes` at the most. */
    suspend fun read(file: DriveFile, maximumBytes: Long): ByteArray

    /**
     * Adds a file, also when one of that name is there. When the connection is lost after Drive has stored it, trying
     * again stores it twice.
     */
    suspend fun add(name: String, bytes: ByteArray): DriveFile

    /** Removes a file for good. One that is gone already is no error. */
    suspend fun remove(file: DriveFile)

    companion object {
        /** The most bytes of one file. Drive takes 5 MB in one request, and the file's name goes with it. */
        const val MAXIMUM_BYTES = 4_990_000
    }
}

/** A file in the folder. */
data class DriveFile(val id: String, val name: String) {
    /** The ID becomes part of an address: it must not lead to another one, nor be a word that is one there. */
    internal val hasUsableId get() = ID.matches(id) && id !in ADDRESSES

    private companion object {
        val ID = Regex("[A-Za-z0-9_-]+")
        val ADDRESSES = setOf("trash", "generateIds")
    }
}

/**
 * The folder's files, and whether that is all of them. It isn't when the folder holds more than the app takes: then
 * a file that isn't in the list may still be in the folder.
 */
data class DriveList(val files: List<DriveFile>, val isWhole: Boolean)

/** Where the token comes from that lets the app into its folder. It is kept in memory only. */
interface DriveTokens {
    /** The token to use now. Throws a `DriveError` with `SignInNeeded` when only the user can give one. */
    suspend fun current(): String

    /** Another token, after Google refused this one. From then on `current` gives the new one too. */
    suspend fun replacing(refused: String): String
}
