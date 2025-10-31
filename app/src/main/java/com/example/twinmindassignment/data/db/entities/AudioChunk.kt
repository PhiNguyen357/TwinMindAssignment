package com.example.twinmindassignment.data.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
	tableName = "audio_chunks",
	indices = [Index(value = ["sessionId", "chunkIndex"], unique = true)]
)
data class AudioChunk(
	@PrimaryKey(autoGenerate = true) val id: Long = 0L,
	val sessionId: Long,
	val chunkIndex: Int,
	val filePath: String,
	val startMs: Long,
	val endMs: Long,
	val isUploaded: Boolean,
	val isTranscribed: Boolean,
	val silenceScore: Float? // 0 = silent, 1 = loud
)


