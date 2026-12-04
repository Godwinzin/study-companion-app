package com.studycompanion.ui.common

import android.content.Context
import com.studycompanion.R
import com.studycompanion.data.remote.ApiError

/** The message to show for each kind of failure. */
fun ApiError.toMessage(context: Context): String = when (this) {
    ApiError.Offline -> context.getString(R.string.ai_error_offline)
    ApiError.Timeout -> context.getString(R.string.ai_error_timeout)
    ApiError.Unauthorized -> context.getString(R.string.ai_error_unauthorized)
    ApiError.RateLimited -> context.getString(R.string.ai_error_rate_limited)
    ApiError.Unknown -> context.getString(R.string.ai_error_unknown)
    // The server's own message is already written for people, so show it when present.
    is ApiError.Server ->
        message?.takeIf { it.isNotBlank() } ?: context.getString(R.string.ai_error_server)
}

/** Whether a Try again button makes sense. A setup problem will not fix itself. */
val ApiError.canRetry: Boolean get() = this !is ApiError.Unauthorized