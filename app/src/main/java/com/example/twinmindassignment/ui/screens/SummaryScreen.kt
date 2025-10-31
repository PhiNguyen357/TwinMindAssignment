package com.example.twinmindassignment.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun SummaryScreen(
	onBack: () -> Unit,
	sessionId: Long? = null,
	viewModel: SummaryViewModel = hiltViewModel()
) {
	val context = LocalContext.current
	val summary by viewModel.summary.collectAsState()

	// Set sessionId immediately when screen loads
	LaunchedEffect(sessionId) {
		if (sessionId != null) {
			android.util.Log.d("SummaryScreen", "Setting sessionId: $sessionId and triggering summary generation")
			viewModel.loadSummary(context, sessionId)
		} else {
			android.util.Log.w("SummaryScreen", "sessionId is null! Cannot generate summary.")
		}
	}

	Column(
		modifier = Modifier
			.fillMaxSize()
			.padding(16.dp)
			.verticalScroll(rememberScrollState()),
		verticalArrangement = Arrangement.spacedBy(16.dp)
	) {
		Button(onClick = onBack) { Text("Back") }
		
		// Show session ID for debugging
		if (sessionId != null) {
			Text("Session ID: $sessionId", style = MaterialTheme.typography.bodySmall)
		}

		val currentSummary = summary
		when {
			currentSummary == null || currentSummary.status == null || currentSummary.status == "generating" -> {
				Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxSize()) {
					CircularProgressIndicator()
					Text(
						if (currentSummary?.status == "generating") "Generating summary..." else "Loading summary...",
						modifier = Modifier.padding(top = 16.dp)
					)
					// Show partial content if available during generation (streaming effect)
					if (currentSummary != null && currentSummary.title != null) {
						Text(currentSummary.title!!, modifier = Modifier.padding(top = 16.dp))
					}
					if (currentSummary != null && currentSummary.summary != null && currentSummary.summary!!.isNotBlank()) {
						Text(
							currentSummary.summary!!,
							modifier = Modifier
								.padding(top = 8.dp)
								.padding(horizontal = 16.dp),
							style = MaterialTheme.typography.bodyMedium
						)
					}
				}
			}
			currentSummary?.status == "error" -> {
				Column(
					modifier = Modifier.fillMaxSize(),
					horizontalAlignment = Alignment.CenterHorizontally,
					verticalArrangement = Arrangement.Center
				) {
					Text(
						"Error generating summary",
						style = MaterialTheme.typography.titleLarge,
						color = MaterialTheme.colorScheme.error,
						modifier = Modifier.padding(bottom = 16.dp)
					)
					if (currentSummary.summary != null) {
						Text(
							currentSummary.summary,
							color = MaterialTheme.colorScheme.onSurface,
							modifier = Modifier.padding(horizontal = 16.dp)
						)
					}
					if (sessionId != null) {
						Button(
							onClick = { viewModel.loadSummary(context, sessionId) },
							modifier = Modifier.padding(top = 16.dp)
						) {
							Text("Retry")
						}
					}
				}
			}
			currentSummary?.status == "completed" -> {
				if (currentSummary != null) {
					// Title section
					Card(modifier = Modifier.fillMaxSize()) {
						Column(modifier = Modifier.padding(16.dp)) {
							Text("Title", style = MaterialTheme.typography.titleMedium)
							Text(currentSummary.title ?: "No title", modifier = Modifier.padding(top = 8.dp))
						}
					}

					// Summary section
					Card(modifier = Modifier.fillMaxSize()) {
						Column(modifier = Modifier.padding(16.dp)) {
							Text("Summary", style = MaterialTheme.typography.titleMedium)
							Text(currentSummary.summary ?: "No summary", modifier = Modifier.padding(top = 8.dp))
						}
					}

					// Action Items section
					Card(modifier = Modifier.fillMaxSize()) {
						Column(modifier = Modifier.padding(16.dp)) {
							Text("Action Items", style = MaterialTheme.typography.titleMedium)
							currentSummary.actionItems?.let {
								it.split("\n").forEach { item ->
									Text("• $item", modifier = Modifier.padding(top = 4.dp))
								}
							} ?: Text("No action items", modifier = Modifier.padding(top = 8.dp))
						}
					}

					// Key Points section
					Card(modifier = Modifier.fillMaxSize()) {
						Column(modifier = Modifier.padding(16.dp)) {
							Text("Key Points", style = MaterialTheme.typography.titleMedium)
							currentSummary.keyPoints?.let {
								it.split("\n").forEach { point ->
									Text("• $point", modifier = Modifier.padding(top = 4.dp))
								}
							} ?: Text("No key points", modifier = Modifier.padding(top = 8.dp))
						}
					}
				} else {
					// No summary yet - show retry button
					Column(
						modifier = Modifier.fillMaxSize(),
						horizontalAlignment = Alignment.CenterHorizontally,
						verticalArrangement = Arrangement.Center
					) {
						Text("No summary available", modifier = Modifier.padding(bottom = 16.dp))
						if (sessionId != null) {
							Button(onClick = { 
								viewModel.loadSummary(context, sessionId)
							}) {
								Text("Generate Summary")
							}
						}
					}
				}
			}
		}
	}
}


