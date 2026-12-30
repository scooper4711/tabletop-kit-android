package io.github.scooper4711.tabletopkit.drive.android

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import io.github.scooper4711.tabletopkit.drive.DriveGrant
import io.github.scooper4711.tabletopkit.drive.DriveGrants

/** Where the app stands after the user tapped to let it into their Drive. */
sealed interface Consent {
    /** Google's window, for the app to launch. What it brings back goes to `DeviceGrants.answer`. */
    class Window(val intent: PendingIntent) : Consent

    /** There is nothing to ask the user, or it went wrong. */
    class Answered(val grant: DriveGrant) : Consent
}

/** Asks the Google services on the device. What their answers mean is decided in `drive`, not here. */
class DeviceGrants(private val client: AuthorizationClient) : DriveGrants {
    constructor(context: Context) : this(Identity.getAuthorizationClient(context.applicationContext))

    override suspend fun ask(scope: String): DriveGrant = when (val consent = consent(request(scope).build())) {
        is Consent.Window -> DriveGrant.NeedsUser
        is Consent.Answered -> consent.grant
    }

    override suspend fun forget(token: String) {
        client.clearToken(ClearTokenRequest.builder().setToken(token).build()).outcome()
    }

    /** Only after the user's tap: asks for the app's hidden folder, with a window when Google needs one. */
    suspend fun askUser(): Consent = consent(request(DriveGrants.FOLDER_SCOPE).build())

    /** Only after the user's tap: as `askUser`, but Google shows the accounts to choose from, also with one in use. */
    suspend fun askForAnotherAccount(): Consent = consent(
        request(DriveGrants.FOLDER_SCOPE).setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT).build()
    )

    /** What Google's window brought back. A window that was closed brings nothing, or says that it was canceled. */
    fun answer(data: Intent?): DriveGrant {
        if (data == null) return DriveGrant.NeedsUser
        return try {
            grant(client.getAuthorizationResultFromIntent(data))
        } catch (failure: ApiException) {
            if (failure.statusCode == CommonStatusCodes.CANCELED) DriveGrant.NeedsUser
            else DriveGrant.Failed(failure.statusCode)
        }
    }

    private fun request(scope: String) = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(scope)))

    private suspend fun consent(request: AuthorizationRequest): Consent =
        when (val outcome = client.authorize(request).outcome()) {
            is Outcome.Failed -> Consent.Answered(DriveGrant.Failed(outcome.status))
            is Outcome.Done -> outcome.value.pendingIntent?.let(Consent::Window)
                ?: Consent.Answered(grant(outcome.value))
        }

    /** Without a token there is only the user to ask: `drive` takes an empty one for that. */
    private fun grant(result: AuthorizationResult): DriveGrant =
        if (result.hasResolution()) DriveGrant.NeedsUser
        else DriveGrant.Given(result.accessToken.orEmpty(), result.grantedScopes.toSet())
}
