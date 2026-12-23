package io.github.scooper4711.tabletopkit.accounts.android

import io.github.scooper4711.tabletopkit.accounts.AccountPurpose
import io.github.scooper4711.tabletopkit.accounts.SealedCredentialFile
import java.io.File

/** Makes an app's credential store: the account sealed in a file with a key in the Keystore. */
object DeviceCredentials {
    /**
     * The store on `file`, sealed with the key named `alias`. The file belongs in `context.noBackupFilesDir`, which is
     * never backed up or moved to another device: the key stays here, so a copy could not be opened there. An app never
     * changes any of the three once it has saved an account, and gives each account a file and an alias of its own.
     */
    fun store(file: File, alias: String, purpose: AccountPurpose): SealedCredentialFile =
        SealedCredentialFile(file, KeystoreCredentialKey(alias), purpose)
}
