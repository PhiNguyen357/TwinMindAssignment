package com.example.twinmindassignment.recording

import android.content.Context
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.twinmindassignment.data.db.dao.RecordingSessionDao
import com.example.twinmindassignment.data.db.entities.RecordingSession
import com.example.twinmindassignment.work.RetryTranscriptionWorker
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecordingRepository @Inject constructor(
	private val sessionDao: RecordingSessionDao
) {

	suspend fun startSession(title: String? = null): Long {
		val now = System.currentTimeMillis()
		val session = RecordingSession(
			id = 0L,
			title = title,
			startedAtEpochMs = now,
			endedAtEpochMs = null,
			status = "active",
			storageDir = null,
			isActive = true
		)
		return sessionDao.upsert(session)
	}

	suspend fun stopSession(sessionId: Long) {
		val existing = sessionDao.observe(sessionId)
		// This is a minimal placeholder; full implementation will update status and end time
	}

	fun retryTranscriptionForSession(context: Context, sessionId: Long) {
		val work = OneTimeWorkRequestBuilder<RetryTranscriptionWorker>()
			.setInputData(RetryTranscriptionWorker.input(sessionId))
			.build()
		WorkManager.getInstance(context).enqueue(work)
	}
}


