package com.example.twinmindassignment.di

import com.example.twinmindassignment.config.ApiConfig
import com.example.twinmindassignment.network.TranscriptionApi
import com.example.twinmindassignment.network.SummaryApi
import com.example.twinmindassignment.network.TranscriptionApiAdapter
import com.example.twinmindassignment.network.SummaryApiAdapter
import com.example.twinmindassignment.network.openai.OpenAITranscriptionApi
import com.example.twinmindassignment.network.openai.OpenAISummaryApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MockApi

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class RealApi

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

	// Mock OkHttpClient for testing
	@Provides
	@MockApi
	@Singleton
	fun provideMockOkHttp(): OkHttpClient {
		val mock = Interceptor { chain ->
			val request: Request = chain.request()
			val json = when (request.url.encodedPath) {
				"/transcribe" -> """
					{ "segments": [ { "startMs": 0, "endMs": 30000, "text": "[mock] transcript for chunk" } ] }
				""".trimIndent()
				"/summarize" -> """
					{
						"title": "Mock Meeting Summary",
						"summary": "This is a mock summary generated from the transcript. It covers the key discussion points and outcomes.",
						"actionItems": ["Action item 1", "Action item 2", "Follow up on next steps"],
						"keyPoints": ["Key point 1", "Key point 2", "Important decision made"]
					}
				""".trimIndent()
				else -> return@Interceptor chain.proceed(request)
			}
			Response.Builder()
				.request(request)
				.code(200)
				.protocol(Protocol.HTTP_1_1)
				.message("OK")
				.body(ResponseBody.create("application/json".toMediaType(), json))
				.build()
		}
		return OkHttpClient.Builder().addInterceptor(mock).build()
	}

	// Real OkHttpClient for API calls
	@Provides
	@RealApi
	@Singleton
	fun provideRealOkHttp(): OkHttpClient {
		return OkHttpClient.Builder()
			.addInterceptor { chain ->
				val request = chain.request().newBuilder()
					.header("User-Agent", "TwinMindAssignment/1.0")
					.build()
				chain.proceed(request)
			}
			.build()
	}

	// Mock Retrofit
	@Provides
	@MockApi
	@Singleton
	fun provideMockRetrofit(@MockApi client: OkHttpClient): Retrofit = Retrofit.Builder()
		.baseUrl("https://mock.local/")
		.client(client)
		.addConverterFactory(MoshiConverterFactory.create())
		.build()

	// OpenAI Retrofit
	@Provides
	@RealApi
	@Singleton
	fun provideOpenAIRetrofit(@RealApi client: OkHttpClient): Retrofit = Retrofit.Builder()
		.baseUrl(ApiConfig.OpenAI.BASE_URL)
		.client(client)
		.addConverterFactory(MoshiConverterFactory.create())
		.build()

	// OpenAI APIs
	@Provides
	@Singleton
	fun provideOpenAITranscriptionApi(@RealApi retrofit: Retrofit): OpenAITranscriptionApi =
		retrofit.create(OpenAITranscriptionApi::class.java)

	@Provides
	@Singleton
	fun provideOpenAISummaryApi(@RealApi retrofit: Retrofit): OpenAISummaryApi =
		retrofit.create(OpenAISummaryApi::class.java)

	// TranscriptionApi - uses adapter or mock based on config
	@Provides
	@Singleton
	fun provideTranscriptionApi(
		@MockApi mockRetrofit: Retrofit,
		openAIApi: OpenAITranscriptionApi?
	): TranscriptionApi {
		return when (ApiConfig.TRANSCRIPTION_PROVIDER) {
			ApiConfig.Provider.MOCK -> {
				mockRetrofit.create(TranscriptionApi::class.java)
			}
			ApiConfig.Provider.OPENAI, ApiConfig.Provider.GEMINI -> {
				TranscriptionApiAdapter(openAIApi)
			}
		}
	}

	// SummaryApi - uses adapter or mock based on config
	@Provides
	@Singleton
	fun provideSummaryApi(
		@MockApi mockRetrofit: Retrofit,
		openAIApi: OpenAISummaryApi?
	): SummaryApi {
		return when (ApiConfig.SUMMARY_PROVIDER) {
			ApiConfig.Provider.MOCK -> {
				mockRetrofit.create(SummaryApi::class.java)
			}
			ApiConfig.Provider.OPENAI, ApiConfig.Provider.GEMINI -> {
				SummaryApiAdapter(openAIApi)
			}
		}
	}
}


