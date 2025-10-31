package com.example.twinmindassignment.config

/**
 * API Configuration
 * 
 * Set your API keys here or use BuildConfig for secure storage.
 * For production, use BuildConfig fields or a secrets.properties file.
 */
object ApiConfig {
	// OpenAI API Keys (get from https://platform.openai.com/api-keys)
	// DO NOT COMMIT REAL KEYS. Use BuildConfig or local.properties.
	const val OPENAI_API_KEY = ""
	
	// Google Gemini API Key (get from https://makersuite.google.com/app/apikey)
	const val GEMINI_API_KEY = "your-gemini-api-key-here"
	
	// API Provider Selection
	enum class Provider {
		OPENAI,      // Use OpenAI Whisper for transcription, GPT for summary
		GEMINI,      // Use Google Gemini 2.5 Flash for both
		MOCK         // Use mock responses (for testing)
	}
	
	// Change this to switch providers
	// Note: Using 'val' instead of 'const val' because enums aren't compile-time constants
	// Using MOCK for demo/testing - switch to OPENAI when ready for production
	val TRANSCRIPTION_PROVIDER = Provider.MOCK
	val SUMMARY_PROVIDER = Provider.MOCK
	
	// API Endpoints
	object OpenAI {
		const val BASE_URL = "https://api.openai.com/v1/"
		const val WHISPER_ENDPOINT = "audio/transcriptions"
		const val CHAT_ENDPOINT = "chat/completions"
		const val MODEL_WHISPER = "whisper-1"
		const val MODEL_GPT = "gpt-4o-mini" // or "gpt-3.5-turbo" for cheaper option
	}
	
	object Gemini {
		const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/"
		const val MODEL = "gemini-2.0-flash-exp"
	}
}

