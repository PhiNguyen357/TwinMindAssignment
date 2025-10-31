package com.example.twinmindassignment.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
	onStartRecording: () -> Unit,
	onOpenSummary: (Long) -> Unit,
	viewModel: DashboardViewModel = hiltViewModel()
) {
	val sessions by viewModel.sessions.collectAsState()
	val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())

	Scaffold(
		topBar = {
			TopAppBar(
				title = { Text("Meetings") }
			)
		}
	) { paddingValues ->
		Column(
			modifier = Modifier
				.fillMaxSize()
				.padding(paddingValues)
				.padding(16.dp)
		) {
			Button(
				onClick = onStartRecording,
				modifier = Modifier
					.fillMaxWidth()
					.padding(bottom = 16.dp)
			) {
				Text("Start Recording")
			}

			if (sessions.isEmpty()) {
				Text(
					text = "No meetings yet. Tap 'Start Recording' to begin.",
					style = MaterialTheme.typography.bodyMedium,
					modifier = Modifier.padding(16.dp),
					color = MaterialTheme.colorScheme.onSurfaceVariant
				)
			} else {
				LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
					items(sessions) { session ->
						Card(
							modifier = Modifier
								.fillMaxWidth()
								.clickable { onOpenSummary(session.id) }
								.padding(vertical = 4.dp)
						) {
							Column(modifier = Modifier.padding(16.dp)) {
								Row(
									modifier = Modifier.fillMaxWidth(),
									horizontalArrangement = Arrangement.SpaceBetween,
									verticalAlignment = Alignment.CenterVertically
								) {
									Text(
										text = session.title ?: "Meeting ${session.id}",
										style = MaterialTheme.typography.titleMedium,
										fontWeight = FontWeight.Bold
									)
									Text(
										text = session.status.uppercase(),
										style = MaterialTheme.typography.labelSmall,
										color = when (session.status) {
											"active" -> MaterialTheme.colorScheme.primary
											"stopped", "completed" -> MaterialTheme.colorScheme.secondary
											"error" -> MaterialTheme.colorScheme.error
											else -> MaterialTheme.colorScheme.onSurfaceVariant
										}
									)
								}
								Text(
									text = dateFormat.format(java.util.Date(session.startedAtEpochMs)),
									style = MaterialTheme.typography.bodySmall,
									color = MaterialTheme.colorScheme.onSurfaceVariant,
									modifier = Modifier.padding(top = 4.dp)
								)
							}
						}
					}
				}
			}
		}
	}
}


