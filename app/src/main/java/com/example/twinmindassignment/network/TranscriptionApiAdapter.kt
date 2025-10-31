package com.example.twinmindassignment.network

import android.util.Log
import com.example.twinmindassignment.config.ApiConfig
import com.example.twinmindassignment.network.openai.OpenAITranscriptionApi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import java.io.File

/**
 * Adapter that implements TranscriptionApi interface using real APIs
 * Supports OpenAI Whisper and Google Gemini
 */
class TranscriptionApiAdapter(
	private val openAIApi: OpenAITranscriptionApi?
) : TranscriptionApi {
	
	override suspend fun transcribe(audio: MultipartBody.Part): TranscriptionResponse {
		return when (ApiConfig.TRANSCRIPTION_PROVIDER) {
			ApiConfig.Provider.OPENAI -> transcribeWithOpenAI(audio)
			ApiConfig.Provider.GEMINI -> transcribeWithGemini(audio) // TODO: Implement Gemini
			ApiConfig.Provider.MOCK -> throw IllegalStateException("Mock should not use adapter")
		}
	}
	
	private suspend fun transcribeWithOpenAI(audio: MultipartBody.Part): TranscriptionResponse {
		// Use rate limiter to prevent concurrent API calls
		return RateLimiter.throttle {
			val openAI = openAIApi ?: throw IllegalStateException("OpenAI API not configured")
			
			// Validate API key is set
			if (ApiConfig.OPENAI_API_KEY == "your-openai-api-key-here" || 
				ApiConfig.OPENAI_API_KEY.isBlank()) {
				throw IllegalStateException("OpenAI API key not configured! Please set OPENAI_API_KEY in ApiConfig.kt")
			}
			
			val authHeader = "Bearer ${ApiConfig.OPENAI_API_KEY}"
			Log.d("TranscriptionApiAdapter", "Calling OpenAI API (throttled)")
			val modelPart = MultipartBody.Part.createFormData("model", ApiConfig.OpenAI.MODEL_WHISPER)
			val formatPart = MultipartBody.Part.createFormData("response_format", "verbose_json")
			
			val response = openAI.transcribe(
				authorization = authHeader,
				file = audio,
				model = modelPart,
				responseFormat = formatPart
			)
			
			// Convert OpenAI Whisper response to our format
			// If segments are available (verbose_json), use them; otherwise use the full text
			val segments = if (!response.segments.isNullOrEmpty()) {
				response.segments.map { whisperSegment ->
					TranscriptionResponse.Segment(
						startMs = (whisperSegment.start * 1000).toLong(),
						endMs = (whisperSegment.end * 1000).toLong(),
						text = whisperSegment.text.trim()
					)
				}
			} else {
				// Fallback: single segment with full text
				listOf(
					TranscriptionResponse.Segment(
						startMs = 0L,
						endMs = 30000L, // Approximate
						text = response.text.trim()
					)
				)
			}
			
			TranscriptionResponse(segments = segments)
		}
	}
	
	private suspend fun transcribeWithGemini(audio: MultipartBody.Part): TranscriptionResponse {
		// TODO: Implement Gemini transcription
		throw NotImplementedError("Gemini transcription not yet implemented")
	}
}

