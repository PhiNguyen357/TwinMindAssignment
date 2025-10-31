package com.example.twinmindassignment.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.example.twinmindassignment.data.db.dao.SummaryDao
import com.example.twinmindassignment.data.db.dao.TranscriptDao
import com.example.twinmindassignment.data.db.entities.Summary
import com.example.twinmindassignment.network.SummaryApi
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class GenerateSummaryWorker @AssistedInject constructor(
	@Assisted appContext: Context,
	@Assisted params: WorkerParameters,
	private val summaryApi: SummaryApi,
	private val transcriptDao: TranscriptDao,
	private val summaryDao: SummaryDao,
) : CoroutineWorker(appContext, params) {

	override suspend fun doWork(): Result {
		val sessionId = inputData.getLong(KEY_SESSION_ID, -1L)
		Log.i("GenerateSummaryWorker", "doWork() called for session: $sessionId")
		
		if (sessionId <= 0) {
			Log.e("GenerateSummaryWorker", "Invalid sessionId: $sessionId")
			return Result.failure()
		}

		return try {
			// Get all transcript segments for this session
			Log.d("GenerateSummaryWorker", "Fetching transcript segments for session $sessionId")
			val segments = transcriptDao.observeForSession(sessionId).first()
			Log.d("GenerateSummaryWorker", "Found ${segments.size} transcript segments")
			
			if (segments.isEmpty()) {
				Log.w("GenerateSummaryWorker", "No transcript segments found for session $sessionId")
				return Result.retry()
			}

			// Combine transcript text
			val transcriptText = segments.joinToString("\n") { it.text }
			Log.d("GenerateSummaryWorker", "Combined transcript length: ${transcriptText.length} chars")

			// Create initial summary record with "generating" status
			// Check if summary already exists to preserve the ID
			val existingSummary = summaryDao.getForSession(sessionId)
			val initialSummary = if (existingSummary != null) {
				// Update existing summary
				existingSummary.copy(
					title = null,
					summary = null,
					actionItems = null,
					keyPoints = null,
					status = "generating",
					updatedAtEpochMs = System.currentTimeMillis()
				)
			} else {
				// Create new summary
				Summary(
					id = 0L, // Room will auto-generate
					sessionId = sessionId,
					title = null,
					summary = null,
					actionItems = null,
					keyPoints = null,
					status = "generating",
					updatedAtEpochMs = System.currentTimeMillis()
				)
			}
			Log.d("GenerateSummaryWorker", "Creating/updating summary record with 'generating' status (existing ID: ${existingSummary?.id})")
			val initialId = summaryDao.upsert(initialSummary)
			Log.d("GenerateSummaryWorker", "Initial summary saved to database with ID: $initialId")

			// Call API to generate summary (with fallback to mock)
			Log.d("GenerateSummaryWorker", "Calling summary API...")
			val response = try {
				summaryApi.summarize(com.example.twinmindassignment.network.SummaryRequest(transcriptText))
			} catch (e: Throwable) {
				Log.w("GenerateSummaryWorker", "Summary API failed, using fallback", e)
				// Fallback mock response
				com.example.twinmindassignment.network.SummaryResponse(
					title = "Meeting Summary",
					summary = "Summary generated from ${segments.size} transcript segments.",
					actionItems = listOf("Review action items", "Follow up on discussion points", "Schedule next meeting"),
					keyPoints = listOf("Key discussion points", "Important decisions made", "Topics covered")
				)
			}

			Log.d("GenerateSummaryWorker", "Summary response received: title=${response.title}, summary length=${response.summary?.length}")

			// Update summary with results - use the ID from the initial summary we just created
			// Fetch the summary again to get the actual generated ID if it was new
			val currentSummary = summaryDao.getForSession(sessionId) ?: run {
				// If somehow missing, create with the returned ID
				initialSummary.copy(id = initialId)
			}
			
			val finalSummary = currentSummary.copy(
				title = response.title,
				summary = response.summary,
				actionItems = response.actionItems?.joinToString("\n"),
				keyPoints = response.keyPoints?.joinToString("\n"),
				status = "completed",
				updatedAtEpochMs = System.currentTimeMillis()
			)
			Log.d("GenerateSummaryWorker", "Saving final summary to database (ID: ${finalSummary.id})")
			summaryDao.upsert(finalSummary)
			Log.d("GenerateSummaryWorker", "Summary saved successfully with ID: ${finalSummary.id}")

			Log.i("GenerateSummaryWorker", "Summary generated for session $sessionId - status: completed")
			Result.success()
		} catch (t: Throwable) {
			val errorMessage = when {
				t.message?.contains("network", ignoreCase = true) == true -> 
					"Network error: Unable to connect to summary service. Please check your internet connection."
				t.message?.contains("timeout", ignoreCase = true) == true -> 
					"Timeout error: Summary generation took too long. Please try again."
				t.message?.contains("API", ignoreCase = true) == true -> 
					"API error: Summary service returned an error. Please try again later."
				else -> 
					"Error generating summary: ${t.message ?: "Unknown error"}. Please try again."
			}
			Log.e("GenerateSummaryWorker", "Summary generation failed: $errorMessage", t)
			// Mark as error with specific error message
			try {
				summaryDao.upsert(
					Summary(
						id = 0L,
						sessionId = sessionId,
						title = null,
						summary = errorMessage, // Store error message in summary field
						actionItems = null,
						keyPoints = null,
						status = "error",
						updatedAtEpochMs = System.currentTimeMillis()
					)
				)
			} catch (_: Throwable) {}
			Result.retry()
		}
	}

	companion object {
		const val KEY_SESSION_ID = "key_session_id"

		fun input(sessionId: Long): Data = Data.Builder()
			.putLong(KEY_SESSION_ID, sessionId)
			.build()
	}
}

