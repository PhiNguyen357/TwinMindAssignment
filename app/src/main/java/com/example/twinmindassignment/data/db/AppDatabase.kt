package com.example.twinmindassignment.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.twinmindassignment.data.db.dao.AudioChunkDao
import com.example.twinmindassignment.data.db.dao.RecordingSessionDao
import com.example.twinmindassignment.data.db.dao.SummaryDao
import com.example.twinmindassignment.data.db.dao.TranscriptDao
import com.example.twinmindassignment.data.db.entities.AudioChunk
import com.example.twinmindassignment.data.db.entities.RecordingSession
import com.example.twinmindassignment.data.db.entities.Summary
import com.example.twinmindassignment.data.db.entities.TranscriptSegment

@Database(
	entities = [RecordingSession::class, AudioChunk::class, TranscriptSegment::class, Summary::class],
	version = 1,
	exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
	abstract fun recordingSessionDao(): RecordingSessionDao
	abstract fun audioChunkDao(): AudioChunkDao
	abstract fun transcriptDao(): TranscriptDao
	abstract fun summaryDao(): SummaryDao
}


