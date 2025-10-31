package com.example.twinmindassignment.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.twinmindassignment.data.db.entities.AudioChunk
import com.example.twinmindassignment.data.db.entities.RecordingSession
import com.example.twinmindassignment.data.db.entities.Summary
import com.example.twinmindassignment.data.db.entities.TranscriptSegment
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordingSessionDao {
	@Insert(onConflict = OnConflictStrategy.REPLACE)
	suspend fun upsert(session: RecordingSession): Long

	@Update
	suspend fun update(session: RecordingSession)

	@Query("SELECT * FROM recording_sessions WHERE id = :id")
	fun observe(id: Long): Flow<RecordingSession?>

	@Query("SELECT * FROM recording_sessions ORDER BY startedAtEpochMs DESC")
	fun observeAll(): Flow<List<RecordingSession>>
}

@Dao
interface AudioChunkDao {
	@Insert(onConflict = OnConflictStrategy.REPLACE)
	suspend fun upsert(chunk: AudioChunk): Long

	@Query("SELECT * FROM audio_chunks WHERE sessionId = :sessionId ORDER BY chunkIndex ASC")
	fun observeForSession(sessionId: Long): Flow<List<AudioChunk>>

	@Query("UPDATE audio_chunks SET isUploaded = :uploaded WHERE id = :id")
	suspend fun markUploaded(id: Long, uploaded: Boolean)

	@Query("UPDATE audio_chunks SET isTranscribed = :transcribed WHERE id = :id")
	suspend fun markTranscribed(id: Long, transcribed: Boolean)
}

@Dao
interface TranscriptDao {
	@Insert(onConflict = OnConflictStrategy.REPLACE)
	suspend fun insertAll(items: List<TranscriptSegment>)

	@Query("SELECT * FROM transcript_segments WHERE sessionId = :sessionId ORDER BY startMs ASC")
	fun observeForSession(sessionId: Long): Flow<List<TranscriptSegment>>
}

@Dao
interface SummaryDao {
	@Insert(onConflict = OnConflictStrategy.REPLACE)
	suspend fun upsert(summary: Summary): Long
	
	@Query("SELECT * FROM summaries WHERE sessionId = :sessionId ORDER BY updatedAtEpochMs DESC LIMIT 1")
	suspend fun getForSession(sessionId: Long): Summary?

	@Query("SELECT * FROM summaries WHERE sessionId = :sessionId ORDER BY updatedAtEpochMs DESC LIMIT 1")
	fun observeForSession(sessionId: Long): Flow<Summary?>
}


