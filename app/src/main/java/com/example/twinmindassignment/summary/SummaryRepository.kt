package com.example.twinmindassignment.summary

import android.content.Context
import android.util.Log
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.twinmindassignment.data.db.dao.SummaryDao
import com.example.twinmindassignment.data.db.entities.Summary
import com.example.twinmindassignment.work.GenerateSummaryWorker
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SummaryRepository @Inject constructor(
	private val summaryDao: SummaryDao
) {
	fun observeSummary(sessionId: Long): Flow<Summary?> = summaryDao.observeForSession(sessionId)

	fun generateSummary(context: Context, sessionId: Long) {
		Log.d("SummaryRepository", "Enqueuing GenerateSummaryWorker for session $sessionId")
		val work = OneTimeWorkRequestBuilder<GenerateSummaryWorker>()
			.setInputData(GenerateSummaryWorker.input(sessionId))
			.build()
		WorkManager.getInstance(context).enqueue(work)
		Log.d("SummaryRepository", "GenerateSummaryWorker enqueued: ${work.id}")
	}
}

