package com.studycompanion.data.remote

/** What a screen receives: either the data, or a clear reason it failed. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Failure(val error: ApiError) : ApiResult<Nothing>
}

sealed interface ApiError {
    /** No internet, or the server cannot be reached at all. */
    data object Offline : ApiError

    /** The server took too long, usually a cold start plus a slow AI answer. */
    data object Timeout : ApiError

    /** Wrong or missing app secret. A setup problem, not a user problem. */
    data object Unauthorized : ApiError

    /** Too many requests in a minute. */
    data object RateLimited : ApiError

    /** The server answered with a message, such as "The AI is unavailable right now". */
    data class Server(val message: String?) : ApiError

    data object Unknown : ApiError
}