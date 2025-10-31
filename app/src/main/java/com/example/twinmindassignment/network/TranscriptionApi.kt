package com.example.twinmindassignment.network

import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

@JsonClass(generateAdapter = true)
data class TranscriptionResponse(
	val segments: List<Segment>
) {
	@JsonClass(generateAdapter = true)
	data class Segment(
		val startMs: Long,
		val endMs: Long,
		val text: String
	)
}

interface TranscriptionApi {
	@Multipart
	@POST("/transcribe")
	suspend fun transcribe(
		@Part audio: MultipartBody.Part
	): TranscriptionResponse
}


