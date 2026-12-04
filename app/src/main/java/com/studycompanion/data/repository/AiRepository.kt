package com.studycompanion.data.repository

import com.squareup.moshi.Moshi
import com.studycompanion.data.remote.*
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiRepository @Inject constructor(
    private val api: StudyApi,
    private val network: NetworkMonitor,
    moshi: Moshi
) {
    private val errorAdapter = moshi.adapter(ErrorBody::class.java)

    /** When the server last answered anything, even with an error. 0 means never. */
    @Volatile
    private var lastHeardAt = 0L

    /** Render sleeps after about 15 minutes, so 10 keeps a safe margin. */
    private val awakeWindowMs = 10 * 60 * 1000L

    fun isProbablyAwake(): Boolean =
        System.currentTimeMillis() - lastHeardAt < awakeWindowMs

    /** Call when an AI screen opens. Does nothing if the server was heard from recently. */
    suspend fun warmUp() {
        if (!isProbablyAwake()) wakeServer()
    }

    suspend fun wakeServer(): ApiResult<HealthResponse> = safeCall { api.health() }

    suspend fun generateQuiz(topic: String?, notes: String?, count: Int): ApiResult<List<QuizQuestionDto>> =
        safeCall { api.quiz(GenerateRequest(topic.blankToNull(), notes.blankToNull(), count)).questions }

    suspend fun generateFlashcards(topic: String?, notes: String?, count: Int): ApiResult<List<FlashcardDto>> =
        safeCall { api.flashcards(GenerateRequest(topic.blankToNull(), notes.blankToNull(), count)).cards }

    suspend fun summarize(notes: String): ApiResult<String> =
        safeCall { api.summary(SummaryRequest(notes)).summary }

    private fun String?.blankToNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    /** Runs a call and turns every possible failure into an [ApiError]. */
    private suspend fun <T> safeCall(block: suspend () -> T): ApiResult<T> {
        // Fail instantly when there is no connection at all.
        if (!network.isOnline()) return ApiResult.Failure(ApiError.Offline)

        return try {
            val data = block()
            lastHeardAt = System.currentTimeMillis()
            ApiResult.Success(data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            lastHeardAt = System.currentTimeMillis()
            ApiResult.Failure(mapHttp(e))
        } catch (e: SocketTimeoutException) {
            ApiResult.Failure(ApiError.Timeout)
        } catch (e: UnknownHostException) {
            ApiResult.Failure(ApiError.Offline)
        } catch (e: ConnectException) {
            ApiResult.Failure(ApiError.Offline)
        } catch (e: java.io.IOException) {
            ApiResult.Failure(ApiError.Offline)
        } catch (e: Exception) {
            ApiResult.Failure(ApiError.Unknown)
        }
    }

    private fun mapHttp(e: HttpException): ApiError = when (e.code()) {
        401 -> ApiError.Unauthorized
        429 -> ApiError.RateLimited
        else -> {
            val message = runCatching {
                e.response()?.errorBody()?.string()?.let { errorAdapter.fromJson(it)?.error }
            }.getOrNull()
            ApiError.Server(message)
        }
    }
}