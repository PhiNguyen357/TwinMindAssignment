package com.example.twinmindassignment.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.twinmindassignment.data.db.dao.RecordingSessionDao
import com.example.twinmindassignment.data.db.entities.RecordingSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
	private val sessionDao: RecordingSessionDao
) : ViewModel() {
	val sessions: StateFlow<List<RecordingSession>> = sessionDao.observeAll()
		.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
}

