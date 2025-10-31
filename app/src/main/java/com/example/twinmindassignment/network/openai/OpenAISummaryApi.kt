package com.example.twinmindassignment.network.openai

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * OpenAI Chat Completions API for summary generation
 * Documentation: https://platform.openai.com/docs/api-reference/chat/create
 */
interface OpenAISummaryApi {
	@POST("chat/completions")
	suspend fun createChatCompletion(
		@Header("Authorization") authorization: String,
		@Body request: ChatCompletionRequest
	): ChatCompletionResponse
}

@JsonClass(generateAdapter = true)
data class ChatCompletionRequest(
	val model: String,
	val messages: List<ChatMessage>,
	val temperature: Double = 0.7,
	@Json(name = "response_format") val responseFormat: ResponseFormat? = null
)

@JsonClass(generateAdapter = true)
data class ChatMessage(
	val role: String, // "system", "user", "assistant"
	val content: String
)

@JsonClass(generateAdapter = true)
data class ResponseFormat(
	val type: String = "json_object" // Force JSON response
)

@JsonClass(generateAdapter = true)
data class ChatCompletionResponse(
	val id: String,
	val choices: List<Choice>
)

@JsonClass(generateAdapter = true)
data class Choice(
	val message: ChatMessage,
	val finishReason: String
)

@JsonClass(generateAdapter = true)
data class StructuredSummary(
	val title: String,
	val summary: String,
	val actionItems: List<String>,
	val keyPoints: List<String>
)

