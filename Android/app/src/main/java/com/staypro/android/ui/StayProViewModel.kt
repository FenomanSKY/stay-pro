// [Diubah oleh Gemini - 2026-12-08] ViewModel utama Stay Pro Android dual-flavor (StateFlow reaktif, Usage Access sync Edisi Standard, Google Drive Sync, & Backup/Restore JSON)
package com.staypro.android.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.staypro.android.StayProApp
import com.staypro.android.data.*
import com.staypro.android.engine.CloudSyncMerger
import com.staypro.android.engine.DEFAULT_DAILY_EXP_TARGET
import com.staypro.android.engine.DEFAULT_MAX_FROZEN_DAYS
import com.staypro.android.engine.FlameLevel
import com.staypro.android.engine.MascotState
import com.staypro.android.engine.RpgEngine
import com.staypro.android.engine.StreakState
import com.staypro.android.engine.TaskDifficulty
import com.staypro.android.engine.XpActionResult
import com.staypro.android.service.PlatformSensorBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

enum class MainTab(val label: String) {
    HOME("Beranda"),
    CALENDAR("Kalender"),
    ACTIVITIES("Aktivitas"),
    SETTINGS("Koneksi"),
}

// [Diubah oleh Gemini - 2026-12-06] Tambahkan isLoading + loadingPlaceholder in-memory agar ViewModel init 0ms tanpa query SQLite di main thread
data class StayProUiState(
    val dashboard: DashboardPayload,
    val selectedTab: MainTab = MainTab.HOME,
    val calYear: Int = LocalDate.now().year,
    val calMonth: Int = LocalDate.now().monthValue,
    val selectedDate: String = LocalDate.now().toString(),
    val calendarMonth: CalendarMonthPayload,
    val dayDetail: DayDetailPayload,
    val isLoading: Boolean = false,
    val suggestionIndex: Int = 0,
    val activityFilter: String = "semua",
    val isSyncing: Boolean = false,
    val isSigningIn: Boolean = false,
    val toastMessage: String? = null,
    val toastIsLevelUp: Boolean = false,
) {
    companion object {
        fun loadingPlaceholder(today: LocalDate): StayProUiState {
            val iso = today.toString()
            val ym = YearMonth.of(today.year, today.monthValue)
            return StayProUiState(
                dashboard = DashboardPayload(
                    todayDate = iso,
                    mascotState = MascotState.MASCOT_NORMAL,
                    mascotMicrocopy = "",
                    flameLevel = FlameLevel.API_SEDANG,
                    streakState = StreakState.ACTIVE,
                    streakCount = 0,
                    frozenDays = 0,
                    alertLevel = "none",
                    rpg = RpgEngine.buildRpgStatus(0, 0, 0, 0, DEFAULT_DAILY_EXP_TARGET),
                    scroll = ScrollSummary(0, 0, 0, 0, 0, 0, 0, 0),
                    tasks = emptyList(),
                    todayNote = "",
                    upcoming = emptyList(),
                    activeFocus = null,
                    suggestions = emptyList(),
                    highlightedSuggestion = null,
                    history7d = emptyList(),
                    storage = StorageSummary(1L, 0, 0, 0, emptyList(), emptyList()),
                    settings = PublicSettings(
                        deviceId = "",
                        deviceName = "Android",
                        dailyScrollLimit = 40,
                        dailyExpTarget = DEFAULT_DAILY_EXP_TARGET,
                        maxFrozenDays = DEFAULT_MAX_FROZEN_DAYS,
                        mascotName = "Sora",
                        gdriveConnected = false,
                        gdriveEmail = "",
                        gdriveName = "",
                        gdriveClientId = "",
                        gdriveClientConfigured = false,
                        gdriveEmbeddedClient = false,
                        onboardingCompleted = false,
                        darkTheme = true,
                        lastSyncAt = null,
                    ),
                ),
                calYear = today.year,
                calMonth = today.monthValue,
                selectedDate = iso,
                calendarMonth = CalendarMonthPayload(
                    year = today.year,
                    month = today.monthValue,
                    daysInMonth = ym.lengthOfMonth(),
                    firstWeekdayMon0 = ym.atDay(1).dayOfWeek.value - 1,
                    days = emptyList(),
                ),
                dayDetail = DayDetailPayload(
                    date = iso,
                    isToday = true,
                    isFuture = false,
                    score = null,
                    tasks = emptyList(),
                    note = "",
                ),
                isLoading = true,
            )
        }
    }
}

class StayProViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as StayProApp
    private val db: StayProDatabase get() = app.database
    private val syncClient: GoogleDriveSyncClient get() = app.syncClient

    private val initialToday = LocalDate.now()
    private val _uiState = MutableStateFlow(StayProUiState.loadingPlaceholder(initialToday))
    val uiState: StateFlow<StayProUiState> = _uiState.asStateFlow()

    init {
        // Muat data awal sepenuhnya di Dispatchers.IO agar frame pertama Compose langsung tampil tanpa blocking main thread
        viewModelScope.launch {
            val cur = _uiState.value
            val (dash, month, detail) = withContext(Dispatchers.IO) {
                db.ensureInitialized()
                PlatformSensorBridge.syncUsageIfNeeded(app, db)
                Triple(
                    db.getDashboard(false),
                    db.getCalendarMonth(cur.calYear, cur.calMonth),
                    db.getDayDetail(cur.selectedDate),
                )
            }
            _uiState.update {
                it.copy(
                    dashboard = dash,
                    calendarMonth = month,
                    dayDetail = detail,
                    isLoading = false,
                )
            }
            if (dash.settings.gdriveConnected) {
                triggerSync(silent = true)
            }
        }
        viewModelScope.launch {
            app.stateVersion.collect { version ->
                if (version > 0L) refresh(justCompleted = false)
            }
        }
        // Ticker 1 detik untuk countdown Focus Mode aktif
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val active = _uiState.value.dashboard.activeFocus
                if (active != null) {
                    val fresh = withContext(Dispatchers.IO) { db.getDashboard(false) }
                    _uiState.update { it.copy(dashboard = fresh) }
                }
            }
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null, toastIsLevelUp = false) }
    }

    private fun showToast(msg: String, isLevelUp: Boolean = false) {
        _uiState.update { it.copy(toastMessage = msg, toastIsLevelUp = isLevelUp) }
    }

    private fun showXpToast(res: XpActionResult, verb: String) {
        when {
            res.leveledUp -> showToast(
                "Naik Level · Sora kini Lv. ${res.newLevel} ${res.newTitle} (+${res.expDelta} XP)",
                isLevelUp = true,
            )
            res.expDelta > 0 -> showToast("$verb · +${res.expDelta} XP")
            res.expDelta < 0 -> showToast("Status quest dibatalkan (${res.expDelta} XP)")
        }
    }

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == MainTab.CALENDAR) refresh(false)
    }

    fun syncUsageNow() {
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                PlatformSensorBridge.syncUsageIfNeeded(app, db)
            }
            refresh(false)
            if (added > 0) {
                showToast("Tersinkron +$added estimasi scroll dari penggunaan hari ini")
            } else if (PlatformSensorBridge.isSensorEnabled(app)) {
                showToast("Durasi penggunaan hari ini sudah mutakhir")
            } else {
                showToast("Aktifkan izin Usage Access terlebih dahulu")
            }
        }
    }

    fun refresh(justCompleted: Boolean = false) {
        viewModelScope.launch {
            val cur = _uiState.value
            val (dash, month, detail) = withContext(Dispatchers.IO) {
                PlatformSensorBridge.syncUsageIfNeeded(app, db)
                Triple(
                    db.getDashboard(justCompleted),
                    db.getCalendarMonth(cur.calYear, cur.calMonth),
                    db.getDayDetail(cur.selectedDate),
                )
            }
            _uiState.update {
                it.copy(
                    dashboard = dash,
                    calendarMonth = month,
                    dayDetail = detail,
                    isLoading = false,
                )
            }
        }
    }

    fun addTask(title: String, difficulty: TaskDifficulty, isPriority: Boolean, scheduledDate: String? = null) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val date = scheduledDate ?: _uiState.value.dashboard.todayDate
            val created = withContext(Dispatchers.IO) {
                db.addTask(clean, isPriority, date, difficulty)
            }
            refresh(false)
            showToast("Quest ditambahkan (+${created.expReward} XP saat selesai)")
            SyncWorker.enqueueImmediate(app)
        }
    }

    fun toggleTask(taskId: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { db.toggleTask(taskId) }
            refresh(justCompleted = res.isCompleted)
            showXpToast(res, "Quest selesai")
            SyncWorker.enqueueImmediate(app)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.deleteTask(taskId) }
            refresh(false)
            showToast("Quest dihapus")
            SyncWorker.enqueueImmediate(app)
        }
    }

    fun startFocus(minutes: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.startFocus(minutes) }
            refresh(false)
            showToast("Mode Fokus $minutes menit aktif")
        }
    }

    fun finishFocus(completed: Boolean) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { db.finishFocus(completed) }
            refresh(justCompleted = completed)
            if (completed) {
                showXpToast(res, "Sesi fokus selesai")
                SyncWorker.enqueueImmediate(app)
            } else {
                showToast("Sesi fokus dibatalkan")
            }
        }
    }

    fun nextSuggestion() {
        _uiState.update { it.copy(suggestionIndex = it.suggestionIndex + 1) }
    }

    fun chooseSuggestion(id: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { db.chooseSuggestion(id) }
            refresh(false)
            showXpToast(res, "Aktivitas diklaim")
            SyncWorker.enqueueImmediate(app)
        }
    }

    fun addSuggestion(title: String, category: String, expReward: Int) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val created = withContext(Dispatchers.IO) { db.addSuggestion(clean, category, expReward) }
            refresh(false)
            showToast("Aktivitas disimpan (+${created.expReward} XP)")
            SyncWorker.enqueueImmediate(app)
        }
    }

    fun setActivityFilter(cat: String) {
        _uiState.update { it.copy(activityFilter = cat) }
    }

    fun selectCalendarDate(dateIso: String) {
        viewModelScope.launch {
            val parsed = LocalDate.parse(dateIso)
            val (month, detail) = withContext(Dispatchers.IO) {
                db.getCalendarMonth(parsed.year, parsed.monthValue) to db.getDayDetail(dateIso)
            }
            _uiState.update {
                it.copy(
                    calYear = parsed.year,
                    calMonth = parsed.monthValue,
                    selectedDate = dateIso,
                    calendarMonth = month,
                    dayDetail = detail,
                )
            }
        }
    }

    fun shiftCalendarMonth(delta: Int) {
        val cur = _uiState.value
        val ym = java.time.YearMonth.of(cur.calYear, cur.calMonth).plusMonths(delta.toLong())
        viewModelScope.launch {
            val month = withContext(Dispatchers.IO) { db.getCalendarMonth(ym.year, ym.monthValue) }
            _uiState.update { it.copy(calYear = ym.year, calMonth = ym.monthValue, calendarMonth = month) }
        }
    }

    fun saveDayNote(dateIso: String, content: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.saveDayNote(dateIso, content) }
            refresh(false)
            showToast("Catatan $dateIso disimpan")
            SyncWorker.enqueueImmediate(app)
        }
    }

    fun updateLimits(scrollLimit: Int, expTarget: Int, deviceName: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.updateLimits(scrollLimit, expTarget, deviceName) }
            refresh(false)
            showToast("Target harian & pengaturan disimpan")
            SyncWorker.enqueueImmediate(app)
        }
    }

    fun updateDailyExpTarget(expTarget: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.updateDailyExpTarget(expTarget) }
            refresh(false)
            showToast("Target poin harian diatur ke $expTarget XP")
            SyncWorker.enqueueImmediate(app)
        }
    }

    fun toggleDarkTheme() {
        viewModelScope.launch {
            val next = !_uiState.value.dashboard.settings.darkTheme
            withContext(Dispatchers.IO) { db.setSetting("dark_theme", next.toString()) }
            refresh(false)
        }
    }

    fun simulateScroll(platform: String = "yt_shorts", delta: Int = 5) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.recordAndroidScroll(platform, delta, delta * 9) }
            refresh(false)
            showToast("Simulasi +$delta scroll tercatat di Android")
        }
    }

    fun completeOnboarding(scrollLimit: Int, expTarget: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.completeOnboarding(scrollLimit, expTarget) }
            refresh(false)
            showToast("Selamat datang! Target $scrollLimit scroll & $expTarget XP aktif.")
        }
    }

    fun resetOnboarding() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { db.setSetting("onboarding_completed", "false") }
            refresh(false)
        }
    }

    fun importGoogleOauthJson(rawJson: String) {
        viewModelScope.launch {
            runCatching {
                val (cid, csec) = CloudSyncMerger.parseGoogleClientJson(rawJson)
                withContext(Dispatchers.IO) {
                    db.setSetting("gdrive_client_id", cid)
                    db.setSetting("gdrive_client_secret", csec)
                }
            }.onSuccess {
                refresh(false)
                showToast("OAuth JSON terpasang. Sekarang tap Masuk dengan Google.")
            }.onFailure { err ->
                showToast("Gagal impor JSON: ${err.message}")
            }
        }
    }

    fun signInWithGoogle(activityContext: Context, onSuccess: (() -> Unit)? = null) {
        if (_uiState.value.isSigningIn) return
        _uiState.update { it.copy(isSigningIn = true) }
        viewModelScope.launch {
            runCatching {
                syncClient.signInWithGoogle(activityContext)
            }.onSuccess { res ->
                _uiState.update { it.copy(isSigningIn = false) }
                refresh(false)
                showToast(res.message)
                onSuccess?.invoke()
            }.onFailure { err ->
                _uiState.update { it.copy(isSigningIn = false) }
                showToast("Login Google gagal: ${err.message}")
            }
        }
    }

    fun disconnectGoogle() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { syncClient.disconnectGoogle() }
            refresh(false)
            showToast("Akun Google Drive diputuskan")
        }
    }

    fun triggerSync(silent: Boolean = false) {
        if (_uiState.value.isSyncing) return
        _uiState.update { it.copy(isSyncing = true) }
        viewModelScope.launch {
            runCatching {
                syncClient.syncNow()
            }.onSuccess { report ->
                _uiState.update { it.copy(isSyncing = false) }
                refresh(false)
                if (!silent) showToast(report.message)
            }.onFailure { err ->
                _uiState.update { it.copy(isSyncing = false) }
                if (!silent) showToast("Sync gagal: ${err.message}")
            }
        }
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        db.exportLocalBackupJson()
    }

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { db.importLocalBackupJson(rawJson) }
            }.onSuccess { msg ->
                refresh(false)
                showToast(msg)
            }.onFailure { err ->
                showToast("Gagal memulihkan JSON: ${err.message}")
            }
        }
    }
}
