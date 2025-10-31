package com.example.twinmindassignment.network

import com.example.twinmindassignment.config.ApiConfig
import com.example.twinmindassignment.network.openai.OpenAISummaryApi
import com.example.twinmindassignment.network.openai.ChatMessage
import com.example.twinmindassignment.network.openai.ChatCompletionRequest
import com.squareup.moshi.Moshi

/**
 * Adapter that implements SummaryApi interface using real LLM APIs
 * Supports OpenAI GPT and Google Gemini
 */
class SummaryApiAdapter(
	private val openAIApi: OpenAISummaryApi?
) : SummaryApi {
	
	private val moshi = Moshi.Builder()
		.build()
	
	override suspend fun summarize(request: SummaryRequest): SummaryResponse {
		return when (ApiConfig.SUMMARY_PROVIDER) {
			ApiConfig.Provider.OPENAI -> summarizeWithOpenAI(request.transcript)
			ApiConfig.Provider.GEMINI -> summarizeWithGemini(request.transcript) // TODO: Implement Gemini
			ApiConfig.Provider.MOCK -> throw IllegalStateException("Mock should not use adapter")
		}
	}
	
	private suspend fun summarizeWithOpenAI(transcript: String): SummaryResponse {
		val openAI = openAIApi ?: throw IllegalStateException("OpenAI API not configured")
		
		val systemPrompt = """
			You are a meeting transcription analyzer. Generate a structured summary in JSON format with the following fields:
			- title: A concise title for the meeting
			- summary: A comprehensive summary of the discussion
			- actionItems: A list of action items (as an array of strings)
			- keyPoints: A list of key points discussed (as an array of strings)
			
			Return ONLY valid JSON, no additional text.
		""".trimIndent()
		
		val messages = listOf(
			ChatMessage(role = "system", content = systemPrompt),
			ChatMessage(role = "user", content = "Please summarize this meeting transcript:\n\n$transcript")
		)
		
		val request = ChatCompletionRequest(
			model = ApiConfig.OpenAI.MODEL_GPT,
			messages = messages,
			temperature = 0.7,
			responseFormat = com.example.twinmindassignment.network.openai.ResponseFormat(type = "json_object")
		)
		
		val response = openAI.createChatCompletion(
			authorization = "Bearer ${ApiConfig.OPENAI_API_KEY}",
			request = request
		)
		
		val content = response.choices.firstOrNull()?.message?.content
			?: throw IllegalStateException("No response from OpenAI")
		
		// Parse JSON response
		val adapter = moshi.adapter(SummaryResponse::class.java)
		return try {
			// The API returns JSON string, parse it
			adapter.fromJson(content) ?: throw IllegalStateException("Failed to parse summary")
		} catch (e: Exception) {
			// Fallback: try to extract from markdown if needed
			throw IllegalStateException("Failed to parse OpenAI response: ${e.message}")
		}
	}
	
	private suspend fun summarizeWithGemini(transcript: String): SummaryResponse {
		// TODO: Implement Gemini summary
		throw NotImplementedError("Gemini summary not yet implemented")
	}
}

