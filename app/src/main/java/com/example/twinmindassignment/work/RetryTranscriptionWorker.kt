package com.example.twinmindassignment.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.WorkManager
import androidx.work.BackoffPolicy
import com.example.twinmindassignment.data.db.dao.AudioChunkDao
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@HiltWorker
class RetryTranscriptionWorker @AssistedInject constructor(
	@Assisted appContext: Context,
	@Assisted params: WorkerParameters,
	private val audioChunkDao: AudioChunkDao,
) : CoroutineWorker(appContext, params) {

	override suspend fun doWork(): Result {
		val sessionId = inputData.getLong(KEY_SESSION_ID, -1L)
		if (sessionId <= 0) return Result.failure()

		return try {
			// Get all untranscribed chunks for this session
			val allChunks = audioChunkDao.observeForSession(sessionId).first()
			val untranscribedChunks = allChunks.filter { !it.isTranscribed }
			
			if (untranscribedChunks.isEmpty()) {
				Log.i("RetryTranscriptionWorker", "No untranscribed chunks for session $sessionId")
				return Result.success()
			}

			Log.i("RetryTranscriptionWorker", "Retrying transcription for ${untranscribedChunks.size} chunks in session $sessionId")

			val workManager = WorkManager.getInstance(applicationContext)
			
			// Enqueue transcription work for each untranscribed chunk
			// Add delays to prevent rate limiting when retrying multiple chunks
			untranscribedChunks.forEachIndexed { idx, chunk ->
				val file = File(chunk.filePath)
				if (file.exists() && file.length() > 44) { // Valid WAV file
					// Stagger the enqueueing to prevent too many concurrent API calls
					if (idx > 0) {
						delay(10_000L * idx) // 10 seconds between each chunk
					}
					
					val work = OneTimeWorkRequestBuilder<TranscribeChunkWorker>()
						.setInputData(TranscribeChunkWorker.input(
							chunkId = chunk.id,
							sessionId = sessionId,
							chunkIndex = chunk.chunkIndex,
							filePath = chunk.filePath,
							retryCount = 0, // Reset retry count for manual retry
							maxRetries = 5 // More retries for manual retry
						))
						.setBackoffCriteria(
							BackoffPolicy.EXPONENTIAL,
							30_000L, // 30 seconds minimum backoff (increased for rate limits)
							TimeUnit.MILLISECONDS
						)
						.build()
					workManager.enqueue(work)
					Log.d("RetryTranscriptionWorker", "Enqueued retry for chunk #${chunk.chunkIndex}")
				} else {
					Log.w("RetryTranscriptionWorker", "Chunk file missing or invalid: ${chunk.filePath}")
				}
			}

			Log.i("RetryTranscriptionWorker", "Successfully enqueued retries for ${untranscribedChunks.size} chunks")
			Result.success()
		} catch (t: Throwable) {
			Log.e("RetryTranscriptionWorker", "Failed to retry transcriptions for session $sessionId", t)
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

