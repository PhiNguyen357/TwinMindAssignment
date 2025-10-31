package com.example.twinmindassignment.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun DashboardScreen(
	onStartRecording: () -> Unit,
	onOpenSummary: (Long) -> Unit,
	viewModel: DashboardViewModel = hiltViewModel()
) {
	val sessions by viewModel.sessions.collectAsState()
	val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())

	Column(
		modifier = Modifier
			.fillMaxSize()
			.padding(16.dp)
	) {
		Text("Meetings", modifier = Modifier.padding(bottom = 16.dp))
		Button(onClick = onStartRecording, modifier = Modifier.padding(bottom = 16.dp)) {
			Text("Start Recording")
		}

		LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
			items(sessions) { session ->
				Card(
					modifier = Modifier
						.fillMaxSize()
						.clickable { onOpenSummary(session.id) }
						.padding(vertical = 4.dp)
				) {
					Column(modifier = Modifier.padding(16.dp)) {
						Text(text = session.title ?: "Meeting ${session.id}")
						Text(
							text = dateFormat.format(java.util.Date(session.startedAtEpochMs)),
							style = androidx.compose.material3.MaterialTheme.typography.bodySmall
						)
						Text(text = "Status: ${session.status}")
					}
				}
			}
		}
	}
}


