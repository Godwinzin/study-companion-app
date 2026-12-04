package com.studycompanion.data.remote

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface StudyApi {

    /** Public route, used to wake the server up. */
    @GET("health")
    suspend fun health(): HealthResponse

    @POST("quiz")
    suspend fun quiz(@Body request: GenerateRequest): QuizResponse

    @POST("flashcards")
    suspend fun flashcards(@Body request: GenerateRequest): FlashcardsResponse

    @POST("summary")
    suspend fun summary(@Body request: SummaryRequest): SummaryResponse
}