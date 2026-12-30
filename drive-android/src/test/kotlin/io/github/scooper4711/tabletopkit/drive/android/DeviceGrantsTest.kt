package io.github.scooper4711.tabletopkit.drive.android

import android.app.PendingIntent
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Status
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import io.github.scooper4711.tabletopkit.drive.DriveGrant
import io.github.scooper4711.tabletopkit.drive.DriveGrants
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

private const val FOLDER = DriveGrants.FOLDER_SCOPE

class DeviceGrantsTest {
    private val google = MadeUpClient()
    private val grants = DeviceGrants(google.client)

    /** Google's client as far as it is used here: what it answers, and what it was asked. */
    private class MadeUpClient {
        var answer: Task<AuthorizationResult> = Tasks.forResult(given())
        var brought: () -> AuthorizationResult = { given() }
        var cleared: Task<Void> = Tasks.forResult(null)
        val asked = mutableListOf<AuthorizationRequest>()
        val forgotten = mutableListOf<String>()

        val client = Proxy.newProxyInstance(
            javaClass.classLoader, arrayOf(AuthorizationClient::class.java)
        ) { _, method, arguments ->
            when (method.name) {
                "authorize" -> answer.also { asked += arguments[0] as AuthorizationRequest }
                "getAuthorizationResultFromIntent" -> brought()
                "clearToken" -> cleared.also { forgotten += (arguments[0] as ClearTokenRequest).token }
                else -> error("Not expected: ${method.name}")
            }
        } as AuthorizationClient
    }

    private fun scopes(request: AuthorizationRequest) = request.requestedScopes.map { it.scopeUri }

    private fun failure(status: Int) = ApiException(Status(status))

    @Test
    fun aTokenComesWithWhatTheUserAllowed() = runTest {
        google.answer = Tasks.forResult(AuthorizationResult(null, "token", null, listOf("other"), null, null))
        val grant = assertIs<DriveGrant.Given>(grants.ask(FOLDER))
        assertEquals("token", grant.token)
        assertEquals(setOf("other"), grant.scopes)
        assertEquals(listOf(listOf(FOLDER)), google.asked.map(::scopes))
    }

    /** A sync asks without the user, so it must never get a window to open. */
    @Test
    fun aSyncIsToldThatGoogleWantsTheUser() = runTest {
        google.answer = Tasks.forResult(window())
        assertEquals(DriveGrant.NeedsUser, grants.ask(FOLDER))
    }

    @Test
    fun theUsersTapGetsTheWindow() = runTest {
        val result = window()
        google.answer = Tasks.forResult(result)
        assertSame(result.pendingIntent, assertIs<Consent.Window>(grants.askUser()).intent)
        google.answer = Tasks.forResult(given())
        assertIs<DriveGrant.Given>(assertIs<Consent.Answered>(grants.askUser()).grant)
    }

    @Test
    fun onlyAnotherAccountAsksWhichOne() = runTest {
        grants.askUser()
        grants.askForAnotherAccount()
        assertEquals(
            listOf(AuthorizationRequest.Prompt.NOT_SET, AuthorizationRequest.Prompt.SELECT_ACCOUNT),
            google.asked.map { it.prompt }
        )
        assertTrue(google.asked.all { scopes(it) == listOf(FOLDER) })
    }

    @Test
    fun aFailureCrossesAsItsNumber() = runTest {
        for ((task, status) in listOf(
            Tasks.forException<AuthorizationResult>(failure(7)) to 7,
            Tasks.forException<AuthorizationResult>(IllegalStateException()) to 13,
            Tasks.forCanceled<AuthorizationResult>() to 16
        )) {
            google.answer = task
            assertEquals(DriveGrant.Failed(status), grants.ask(FOLDER))
        }
    }

    @Test
    fun anAnswerWithoutATokenHasAnEmptyOne() = runTest {
        google.answer = Tasks.forResult(AuthorizationResult(null, null, null, listOf(FOLDER), null, null))
        assertEquals("", assertIs<DriveGrant.Given>(grants.ask(FOLDER)).token)
    }

    @Test
    fun theWindowsAnswerIsRead() {
        assertEquals("token", assertIs<DriveGrant.Given>(grants.answer(Intent())).token)
        google.brought = { throw failure(8) }
        assertEquals(DriveGrant.Failed(8), grants.answer(Intent()))
        google.brought = { window() }
        assertEquals(DriveGrant.NeedsUser, grants.answer(Intent()))
    }

    @Test
    fun aClosedWindowLeavesItToTheUser() {
        assertEquals(DriveGrant.NeedsUser, grants.answer(null))
        google.brought = { throw failure(16) }
        assertEquals(DriveGrant.NeedsUser, grants.answer(Intent()))
    }

    @Test
    fun aTokenIsForgottenAndAFailureSaysNothing() = runTest {
        grants.forget("first")
        google.cleared = Tasks.forException(failure(8))
        grants.forget("second")
        assertEquals(listOf("first", "second"), google.forgotten)
    }

    @Test
    fun aCanceledCallerStopsWaiting() = runTest {
        val slow = TaskCompletionSource<AuthorizationResult>()
        google.answer = slow.task
        val call = async { grants.ask(FOLDER) }
        yield()
        assertFalse(call.isCompleted)
        call.cancel()
        call.join()
        assertTrue(call.isCancelled)
        slow.setResult(given())
    }

    @Test
    fun driveIsOfferedWhereTheServicesAre() {
        for (missing in listOf(1, 3, 9)) assertFalse(GoogleServices.areThere(missing), "connection $missing")
        for (there in listOf(0, 2, 18)) assertTrue(GoogleServices.areThere(there), "connection $there")
    }
}

private fun given() = AuthorizationResult(null, "token", null, listOf(FOLDER), null, null)

/** Android gives no way to make a window's intent on the JDK, so its hidden constructor does. */
private fun window(): AuthorizationResult {
    val intent = PendingIntent::class.java.getDeclaredConstructor().apply { isAccessible = true }.newInstance()
    return AuthorizationResult(null, null, null, emptyList(), null, intent)
}
