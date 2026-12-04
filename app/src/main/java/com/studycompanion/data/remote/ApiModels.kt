package com.studycompanion.data.remote

import com.squareup.moshi.JsonClass

// ----- Requests (null fields are left out of the JSON) -----

@JsonClass(generateAdapter = true)
data class GenerateRequest(
    val topic: String? = null,
    val notes: String? = null,
    val count: Int? = null
)

@JsonClass(generateAdapter = true)
data class SummaryRequest(val notes: String)

// ----- Responses -----

@JsonClass(generateAdapter = true)
data class QuizQuestionDto(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String = ""
)

@JsonClass(generateAdapter = true)
data class QuizResponse(val questions: List<QuizQuestionDto>)

@JsonClass(generateAdapter = true)
data class FlashcardDto(val front: String, val back: String)

@JsonClass(generateAdapter = true)
data class FlashcardsResponse(val cards: List<FlashcardDto>)

@JsonClass(generateAdapter = true)
data class SummaryResponse(val summary: String)

@JsonClass(generateAdapter = true)
data class HealthResponse(val status: String)

/** The server's error format: {"error": "message"}. */
@JsonClass(generateAdapter = true)
data class ErrorBody(val error: String? = null)