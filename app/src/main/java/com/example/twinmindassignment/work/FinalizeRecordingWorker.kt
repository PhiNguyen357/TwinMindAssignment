package com.example.twinmindassignment.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.twinmindassignment.data.db.dao.AudioChunkDao
import com.example.twinmindassignment.data.db.dao.RecordingSessionDao
import com.example.twinmindassignment.data.db.dao.TranscriptDao
import com.example.twinmindassignment.data.db.entities.RecordingSession
import com.example.twinmindassignment.work.GenerateSummaryWorker
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import kotlinx.coroutines.flow.first

@HiltWorker
class FinalizeRecordingWorker @AssistedInject constructor(
	@Assisted appContext: Context,
	@Assisted params: WorkerParameters,
	private val sessionDao: RecordingSessionDao,
	private val audioChunkDao: AudioChunkDao,
	private val transcriptDao: TranscriptDao,
) : CoroutineWorker(appContext, params) {

	override suspend fun doWork(): Result {
		val sessionId = inputData.getLong(KEY_SESSION_ID, -1L)
		if (sessionId <= 0) return Result.failure()

		return try {
			// Get session
			val session = sessionDao.observe(sessionId).first() ?: return Result.failure()
			
			// Mark session as stopped
			val updatedSession = session.copy(
				status = "stopped",
				isActive = false,
				endedAtEpochMs = System.currentTimeMillis()
			)
			sessionDao.update(updatedSession)

			// Find last chunk that might not be finalized
			val chunks = audioChunkDao.observeForSession(sessionId).first()
			val lastChunk = chunks.maxByOrNull { it.chunkIndex }
			
			if (lastChunk != null) {
				val file = File(lastChunk.filePath)
				if (file.exists() && file.length() > 44) { // Has WAV header + data
					Log.i("FinalizeRecordingWorker", "Last chunk #${lastChunk.chunkIndex} exists and is valid")
				} else {
					Log.w("FinalizeRecordingWorker", "Last chunk file missing or invalid: ${lastChunk.filePath}")
				}
			}

			// Check for untranscribed chunks and trigger retry worker
			val untranscribedCount = chunks.count { !it.isTranscribed }
			if (untranscribedCount > 0) {
				Log.i("FinalizeRecordingWorker", "Found $untranscribedCount untranscribed chunks, enqueuing retry worker")
				val retryWork = OneTimeWorkRequestBuilder<RetryTranscriptionWorker>()
					.setInputData(RetryTranscriptionWorker.input(sessionId))
					.build()
				WorkManager.getInstance(applicationContext).enqueue(retryWork)
			} else {
				Log.i("FinalizeRecordingWorker", "All chunks are transcribed")
				// Check if we have transcript segments, then trigger summary
				val transcriptSegments = transcriptDao.observeForSession(sessionId).first()
				if (transcriptSegments.isNotEmpty()) {
					Log.i("FinalizeRecordingWorker", "Triggering summary generation for session $sessionId")
					val summaryWork = OneTimeWorkRequestBuilder<GenerateSummaryWorker>()
						.setInputData(GenerateSummaryWorker.input(sessionId))
						.build()
					WorkManager.getInstance(applicationContext).enqueue(summaryWork)
				} else {
					Log.w("FinalizeRecordingWorker", "No transcript segments found, skipping summary")
				}
			}

			Log.i("FinalizeRecordingWorker", "Finalized recording session $sessionId")
			Result.success()
		} catch (t: Throwable) {
			Log.e("FinalizeRecordingWorker", "Failed to finalize session $sessionId", t)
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

