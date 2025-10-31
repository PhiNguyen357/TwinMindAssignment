package com.example.twinmindassignment.work

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.example.twinmindassignment.config.ApiConfig
import com.example.twinmindassignment.data.db.dao.AudioChunkDao
import com.example.twinmindassignment.data.db.dao.TranscriptDao
import com.example.twinmindassignment.data.db.entities.TranscriptSegment
import com.example.twinmindassignment.network.TranscriptionApi
import com.example.twinmindassignment.network.TranscriptionResponse
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File

@HiltWorker
class TranscribeChunkWorker @AssistedInject constructor(
	@Assisted appContext: Context,
	@Assisted params: WorkerParameters,
	private val transcriptionApi: TranscriptionApi,
	private val transcriptDao: TranscriptDao,
	private val audioChunkDao: AudioChunkDao,
) : CoroutineWorker(appContext, params) {

	override suspend fun doWork(): Result {
		Log.i("TranscribeChunkWorker", "doWork() called")
		
		val chunkId = inputData.getLong(KEY_CHUNK_ID, -1L)
		val sessionId = inputData.getLong(KEY_SESSION_ID, -1L)
		val filePath = inputData.getString(KEY_FILE_PATH)
		val chunkIndex = inputData.getInt(KEY_CHUNK_INDEX, -1)
		val retryCount = inputData.getInt(KEY_RETRY_COUNT, 0)
		val maxRetries = inputData.getInt(KEY_MAX_RETRIES, MAX_RETRIES_DEFAULT)
		
		Log.d("TranscribeChunkWorker", "Input: chunkId=$chunkId, sessionId=$sessionId, chunkIndex=$chunkIndex, filePath=$filePath")
		
		if (filePath == null) {
			Log.e("TranscribeChunkWorker", "filePath is null")
			return Result.failure()
		}
		
		if (chunkId <= 0 || sessionId <= 0 || chunkIndex < 0) {
			Log.e("TranscribeChunkWorker", "Invalid parameters: chunkId=$chunkId, sessionId=$sessionId, chunkIndex=$chunkIndex")
			return Result.failure()
		}

		// Check if file still exists
		val file = File(filePath)
		if (!file.exists()) {
			Log.e("TranscribeChunkWorker", "Chunk file missing: $filePath")
			return Result.failure()
		}
		
		Log.d("TranscribeChunkWorker", "File exists: ${file.exists()}, size: ${file.length()}")

        return try {
			Log.d("TranscribeChunkWorker", "Transcribing chunk #$chunkIndex with provider: ${ApiConfig.TRANSCRIPTION_PROVIDER}")
			
			val segments: List<TranscriptSegment>
			
			if (ApiConfig.TRANSCRIPTION_PROVIDER == ApiConfig.Provider.MOCK) {
				// Mock path: create a single segment per chunk
				segments = listOf(
					TranscriptSegment(
						id = 0L,
						sessionId = sessionId,
						chunkIndex = chunkIndex,
						startMs = 0,
						endMs = 30_000,
						text = "[mock] transcript for ${file.name}"
					)
				)
			} else {
				// Real API path: call transcription service
				val audioBody = file.asRequestBody("audio/wav".toMediaType())
				val audioPart = MultipartBody.Part.createFormData("file", file.name, audioBody)
				
				Log.d("TranscribeChunkWorker", "Calling transcription API for chunk #$chunkIndex")
				val response = transcriptionApi.transcribe(audioPart)
				
				Log.d("TranscribeChunkWorker", "Received ${response.segments.size} segments from API")
				
				// Convert API response to database entities
				segments = response.segments.map { apiSegment ->
					TranscriptSegment(
						id = 0L,
						sessionId = sessionId,
						chunkIndex = chunkIndex,
						startMs = apiSegment.startMs,
						endMs = apiSegment.endMs,
						text = apiSegment.text
					)
				}
			}
            
            Log.d("TranscribeChunkWorker", "Inserting ${segments.size} segments into database")
            // Insert segments - Room suspend functions handle transactions automatically
            transcriptDao.insertAll(segments)
            Log.d("TranscribeChunkWorker", "Segments inserted, marking chunk as transcribed")
            audioChunkDao.markTranscribed(chunkId, true)
            
            Log.i("TranscribeChunkWorker", "Transcribed chunk #$chunkIndex (session=$sessionId) → ${segments.size} segments inserted")
            Result.success()
        } catch (t: Throwable) {
			// Check if it's a rate limit error (429)
			val isRateLimit = t is HttpException && t.code() == 429
			val errorMessage = if (isRateLimit) {
				"Rate limit exceeded (HTTP 429) - too many requests"
			} else {
				"Transcription failed: ${t.message}"
			}
			
            Log.e("TranscribeChunkWorker", "$errorMessage for chunk #$chunkIndex (attempt ${retryCount + 1}/$maxRetries)")
            if (!isRateLimit) {
				t.printStackTrace()
			}
            
            if (retryCount < maxRetries) {
				if (isRateLimit) {
					// For rate limits, add extra delay before retry
					Log.w("TranscribeChunkWorker", "Rate limited - waiting 60 seconds before retry for chunk #$chunkIndex")
					delay(60_000) // Wait 60 seconds for rate limit
				} else {
					Log.w("TranscribeChunkWorker", "Retrying chunk #$chunkIndex")
				}
				// WorkManager will retry with exponential backoff
				// Chunk is preserved - not marked as transcribed, so it can be retried
				Result.retry()
            } else {
				// Max retries exceeded, mark as failed but don't lose the chunk
				Log.e("TranscribeChunkWorker", "Max retries exceeded for chunk #$chunkIndex. Chunk preserved for manual retry.")
				// Don't mark as transcribed - it will be retried by RetryTranscriptionWorker
				Result.failure()
            }
        }
	}

	companion object {
		const val KEY_CHUNK_ID = "key_chunk_id"
		const val KEY_SESSION_ID = "key_session_id"
		const val KEY_CHUNK_INDEX = "key_chunk_index"
		const val KEY_FILE_PATH = "key_file_path"
		const val KEY_RETRY_COUNT = "key_retry_count"
		const val KEY_MAX_RETRIES = "key_max_retries"
		private const val MAX_RETRIES_DEFAULT = 3

		fun input(chunkId: Long, sessionId: Long, chunkIndex: Int, filePath: String, retryCount: Int = 0, maxRetries: Int = MAX_RETRIES_DEFAULT): Data =
			Data.Builder()
				.putLong(KEY_CHUNK_ID, chunkId)
				.putLong(KEY_SESSION_ID, sessionId)
				.putInt(KEY_CHUNK_INDEX, chunkIndex)
				.putString(KEY_FILE_PATH, filePath)
				.putInt(KEY_RETRY_COUNT, retryCount)
				.putInt(KEY_MAX_RETRIES, maxRetries)
				.build()
	}
}


