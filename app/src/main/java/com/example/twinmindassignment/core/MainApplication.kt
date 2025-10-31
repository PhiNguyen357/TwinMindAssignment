package com.example.twinmindassignment.core

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MainApplication : Application(), Configuration.Provider {

	@Inject 
	lateinit var workerFactory: HiltWorkerFactory

	override fun onCreate() {
		super.onCreate()
		android.util.Log.d("MainApplication", "onCreate() - Ensuring Hilt workerFactory is injected")
		
		// CRITICAL: Access workerFactory here to trigger Hilt injection
		// This must happen before any WorkManager.getInstance() calls
		try {
			val factory = workerFactory
			android.util.Log.i("MainApplication", "WorkerFactory ready: ${factory::class.java.name}")
			
			// CRITICAL: Explicitly initialize WorkManager with our configuration
			// This MUST happen before any getInstance() calls to ensure our Hilt factory is used
			// With auto-initialization disabled in AndroidManifest, this will be the first initialization
			val config = workManagerConfiguration
			android.util.Log.d("MainApplication", "Initializing WorkManager with factory: ${config.workerFactory::class.java.name}")
			
			// Force initialization - now that auto-init is disabled, this will work
			androidx.work.WorkManager.initialize(this, config)
			android.util.Log.i("MainApplication", "WorkManager initialized successfully with Hilt configuration")
		} catch (e: IllegalStateException) {
			// This should NOT happen now that auto-init is disabled, but log if it does
			android.util.Log.e("MainApplication", "ERROR: WorkManager already initialized despite disabling auto-init!", e)
		} catch (e: UninitializedPropertyAccessException) {
			android.util.Log.e("MainApplication", "FATAL: workerFactory not injected by Hilt!", e)
		} catch (e: Exception) {
			android.util.Log.e("MainApplication", "Error initializing WorkManager", e)
			e.printStackTrace()
		}
	}

	override val workManagerConfiguration: Configuration
		get() = run {
			android.util.Log.d("MainApplication", "workManagerConfiguration getter called")
			Configuration.Builder()
				.setWorkerFactory(workerFactory)
				.build()
		}
}


