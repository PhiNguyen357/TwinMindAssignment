package com.example.twinmindassignment.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "summaries")
data class Summary(
	@PrimaryKey(autoGenerate = true) val id: Long = 0L,
	val sessionId: Long,
	val title: String?,
	val summary: String?,
	val actionItems: String?, // JSON string array or newline list
	val keyPoints: String?,   // JSON string array or newline list
	val status: String,       // generating, completed, error
	val updatedAtEpochMs: Long
)


