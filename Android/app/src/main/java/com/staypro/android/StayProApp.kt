// [Diubah oleh Gemini - 2026-12-06] Application singleton Stay Pro Android (lazy SQLite + background WorkManager schedule agar bebas ANR cold start)
package com.staypro.android

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.SvgDecoder
import com.staypro.android.data.GoogleDriveSyncClient
import com.staypro.android.data.StayProDatabase
import com.staypro.android.data.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class StayProApp : Application(), ImageLoaderFactory {
    val database: StayProDatabase by lazy { StayProDatabase(this) }
    val syncClient: GoogleDriveSyncClient by lazy { GoogleDriveSyncClient(database) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _stateVersion = MutableStateFlow(0L)
    val stateVersion: StateFlow<Long> = _stateVersion.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        // Jadwalkan WorkManager & siapkan SQLite di Dispatchers.IO agar main thread tidak pernah terblokir saat cold start
        appScope.launch {
            runCatching { database.ensureInitialized() }
            runCatching { SyncWorker.schedulePeriodic(this@StayProApp) }
        }
    }

    fun notifyStateChanged() {
        _stateVersion.value = _stateVersion.value + 1L
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
}
