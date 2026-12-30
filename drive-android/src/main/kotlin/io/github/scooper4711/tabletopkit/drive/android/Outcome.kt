package io.github.scooper4711.tabletopkit.drive.android

import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.tasks.Task
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** How one of Google's tasks ended. */
internal sealed interface Outcome<out T> {
    class Done<T>(val value: T) : Outcome<T>
    class Failed(val status: Int) : Outcome<Nothing>
}

/**
 * Waits for the task. A caller that is canceled stops waiting at once; the task can't be stopped and ends unheard. A
 * task that Google cancels is a failure like any other, and never looks like the caller's own cancel.
 */
internal suspend fun <T> Task<T>.outcome(): Outcome<T> = suspendCancellableCoroutine { waiting ->
    addOnCompleteListener(AT_ONCE) { task -> waiting.resume(task.ended()) }
}

private fun <T> Task<T>.ended(): Outcome<T> = when {
    isCanceled -> Outcome.Failed(CommonStatusCodes.CANCELED)
    isSuccessful -> Outcome.Done(result)
    else -> Outcome.Failed((exception as? ApiException)?.statusCode ?: CommonStatusCodes.ERROR)
}

/** On Google's own thread: the coroutine goes on in its own place anyway, and the main thread isn't needed. */
private val AT_ONCE = Executor { it.run() }
