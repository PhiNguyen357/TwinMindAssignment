package com.example.twinmindassignment.network

import com.squareup.moshi.JsonClass
import retrofit2.http.Body
import retrofit2.http.POST

@JsonClass(generateAdapter = true)
data class SummaryRequest(
	val transcript: String
)

@JsonClass(generateAdapter = true)
data class SummaryResponse(
	val title: String?,
	val summary: String?,
	val actionItems: List<String>?,
	val keyPoints: List<String>?
)

interface SummaryApi {
	@POST("/summarize")
	suspend fun summarize(@Body request: SummaryRequest): SummaryResponse
}

