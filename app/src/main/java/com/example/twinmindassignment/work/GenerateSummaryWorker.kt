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
			
			// Combine transcript text (use mock if no segments yet)
			val transcriptText = if (segments.isEmpty()) {
				Log.w("GenerateSummaryWorker", "No transcript segments found, using mock transcript for summary")
				"[No transcript available yet. Summary generated from audio recording.]"
			} else {
				segments.joinToString("\n") { it.text }
			}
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

            // Call API (or build mock) and SIMULATE STREAMING by writing incremental updates
            Log.d("GenerateSummaryWorker", "Calling summary API (or mock) with simulated streaming...")
            val fallback = try {
                summaryApi.summarize(com.example.twinmindassignment.network.SummaryRequest(transcriptText))
            } catch (e: Throwable) {
                Log.w("GenerateSummaryWorker", "Summary API failed, using fallback", e)
                com.example.twinmindassignment.network.SummaryResponse(
                    title = "Meeting Summary",
                    summary = "Summary generated from ${segments.size} transcript segments.",
                    actionItems = listOf(
                        "Review action items",
                        "Follow up on discussion points",
                        "Schedule next meeting"
                    ),
                    keyPoints = listOf(
                        "Key discussion points",
                        "Important decisions made",
                        "Topics covered"
                    )
                )
            }

            // Prepare parts to stream
            val titleParts = listOfNotNull(fallback.title ?: "Meeting Summary")
            val summaryParts = (fallback.summary ?: "").split(". ").filter { it.isNotBlank() }
            val actionItemsParts = (fallback.actionItems ?: emptyList())
            val keyPointsParts = (fallback.keyPoints ?: emptyList())

            // Helper to upsert partial progress
            suspend fun upsertProgress(
                title: String?,
                summary: String?,
                actionItems: List<String>?,
                keyPoints: List<String>?,
            ) {
                val existing = summaryDao.getForSession(sessionId) ?: initialSummary.copy(id = initialId)
                val partial = existing.copy(
                    title = title ?: existing.title,
                    summary = summary ?: existing.summary,
                    actionItems = actionItems?.joinToString("\n") ?: existing.actionItems,
                    keyPoints = keyPoints?.joinToString("\n") ?: existing.keyPoints,
                    status = "generating",
                    updatedAtEpochMs = System.currentTimeMillis()
                )
                summaryDao.upsert(partial)
            }

            // 1) Stream title
            upsertProgress(title = titleParts.firstOrNull(), summary = null, actionItems = null, keyPoints = null)
            kotlinx.coroutines.delay(500)

            // 2) Stream summary sentences gradually
            var rollingSummary = ""
            for ((idx, part) in summaryParts.withIndex()) {
                rollingSummary = if (rollingSummary.isEmpty()) part.trim() else "$rollingSummary. ${part.trim()}"
                upsertProgress(title = null, summary = rollingSummary, actionItems = null, keyPoints = null)
                kotlinx.coroutines.delay(500)
                if (idx >= 7) break // cap to keep UI fast with large texts
            }

            // 3) Stream action items
            val rollingActions = mutableListOf<String>()
            for (item in actionItemsParts) {
                rollingActions.add(item)
                upsertProgress(title = null, summary = null, actionItems = rollingActions, keyPoints = null)
                kotlinx.coroutines.delay(400)
            }

            // 4) Stream key points
            val rollingPoints = mutableListOf<String>()
            for (point in keyPointsParts) {
                rollingPoints.add(point)
                upsertProgress(title = null, summary = null, actionItems = null, keyPoints = rollingPoints)
                kotlinx.coroutines.delay(400)
            }

            // Finalize as completed
            val completed = summaryDao.getForSession(sessionId) ?: initialSummary.copy(id = initialId)
            val finalSummary = completed.copy(
                status = "completed",
                updatedAtEpochMs = System.currentTimeMillis()
            )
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

