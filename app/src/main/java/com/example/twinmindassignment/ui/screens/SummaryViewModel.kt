package com.example.twinmindassignment.ui.screens

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.twinmindassignment.data.db.entities.Summary
import com.example.twinmindassignment.summary.SummaryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SummaryViewModel @Inject constructor(
	private val summaryRepository: SummaryRepository
) : ViewModel() {

	private val _sessionId = MutableStateFlow<Long?>(null)

	val summary: StateFlow<Summary?> = _sessionId
		.flatMapLatest { id -> 
			Log.d("SummaryViewModel", "Observing summary for session: $id")
			if (id != null) {
				summaryRepository.observeSummary(id)
					.onEach { summary -> 
						Log.d("SummaryViewModel", "Summary Flow emitted: status=${summary?.status}, title=${summary?.title?.take(30)}, id=${summary?.id}")
					}
			} else {
				flowOf(null)
			}
		}
		.stateIn(
			scope = viewModelScope, 
			started = SharingStarted.WhileSubscribed(5000), // Keep subscribed while active
			initialValue = null
		)

	fun loadSummary(context: Context, sessionId: Long) {
		Log.d("SummaryViewModel", "loadSummary called for session: $sessionId")
		_sessionId.value = sessionId
		// Trigger summary generation if not already generating/completed
		summaryRepository.generateSummary(context, sessionId)
	}
}

