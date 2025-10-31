package com.example.twinmindassignment

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.twinmindassignment.ui.screens.DashboardScreen
import com.example.twinmindassignment.ui.screens.RecordingScreen
import com.example.twinmindassignment.ui.screens.SummaryScreen
import com.example.twinmindassignment.ui.theme.TwinMindAssignmentTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TwinMindAssignmentTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    AppNavHost()
                }
            }
        }
    }
}

private object Routes {
    const val Dashboard = "dashboard"
    const val Record = "record"
    const val Summary = "summary/{sessionId}"
}

@Composable
private fun AppNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = Routes.Dashboard) {
        composable(Routes.Dashboard) {
            DashboardScreen(
                onStartRecording = { navController.navigate(Routes.Record) },
                onOpenSummary = { sessionId -> navController.navigate("summary/$sessionId") }
            )
        }
        composable(Routes.Record) {
            RecordingScreen(
                onBack = { navController.popBackStack() },
                onOpenSummary = { sessionId -> 
                    if (sessionId != null) {
                        navController.navigate("summary/$sessionId")
                    } else {
                        // Show error or navigate to dashboard
                        navController.popBackStack()
                    }
                }
            )
        }
        composable(
            route = Routes.Summary,
            arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
        ) { backStackEntry ->
            val sessionIdArg = backStackEntry.arguments?.getLong("sessionId") ?: 0L
            android.util.Log.d("MainActivity", "Navigating to Summary with sessionId: $sessionIdArg")
            val sessionId = if (sessionIdArg > 0) sessionIdArg else null
            if (sessionId == null) {
                android.util.Log.w("MainActivity", "Invalid sessionId ($sessionIdArg), cannot show summary")
            }
            SummaryScreen(
                onBack = { navController.popBackStack() },
                sessionId = sessionId
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    TwinMindAssignmentTheme {
        AppNavHost()
    }
}