package com.example.twinmindassignment.network.openai

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

/**
 * OpenAI Whisper API for transcription
 * Documentation: https://platform.openai.com/docs/api-reference/audio/createTranscription
 */
interface OpenAITranscriptionApi {
	@Multipart
	@POST("audio/transcriptions")
	suspend fun transcribe(
		@Header("Authorization") authorization: String,
		@Part file: MultipartBody.Part,
		@Part model: MultipartBody.Part,
		@Part language: MultipartBody.Part? = null,
		@Part responseFormat: MultipartBody.Part? = null
	): OpenAIWhisperResponse
}

@JsonClass(generateAdapter = true)
data class OpenAIWhisperResponse(
	val text: String,
	val segments: List<WhisperSegment>? = null,
	val language: String? = null
)

@JsonClass(generateAdapter = true)
data class WhisperSegment(
	val id: Int,
	val start: Double,
	val end: Double,
	val text: String
)

