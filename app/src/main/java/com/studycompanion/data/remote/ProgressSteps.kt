package com.studycompanion.data.remote

import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val PROGRESS_STEP_MS = 3_500L

/**
 * Runs [call] and, while it runs, calls [onStep] with 0, 1, 2 ... every [stepMs].
 * The screen shows the message for each step. When the steps run out, the last
 * message simply stays on screen until the call finishes.
 */
suspend fun <T> withProgress(
    steps: Int,
    stepMs: Long = PROGRESS_STEP_MS,
    onStep: (Int) -> Unit,
    call: suspend () -> ApiResult<T>
): ApiResult<T> = coroutineScope {
    val ticker = launch {
        for (i in 0 until steps) {
            onStep(i)       // step 0 fires at once, so the first line appears immediately
            delay(stepMs)
        }
    }
    try {
        call()
    } finally {
        ticker.cancel()     // the call finished, so stop the messages
    }
}