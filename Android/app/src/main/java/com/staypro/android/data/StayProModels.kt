// [Diubah oleh Gemini - 2026-12-06] Model domain & payload UI Stay Pro Android (sejajar 1:1 dengan Windows Desktop v1.5)
package com.staypro.android.data

import com.staypro.android.engine.CloudFileInfo
import com.staypro.android.engine.FlameLevel
import com.staypro.android.engine.MascotState
import com.staypro.android.engine.RpgProfileStatus
import com.staypro.android.engine.StreakState
import com.staypro.android.engine.TaskDifficulty

data class TaskItem(
    val id: String,
    val title: String,
    val notes: String? = null,
    val scheduledDate: String,
    val difficulty: TaskDifficulty,
    val expReward: Int,
    val isPriority: Boolean,
    val isCompleted: Boolean,
    val completedAt: String? = null,
)

data class ActivitySuggestion(
    val id: String,
    val title: String,
    val category: String,
    val expReward: Int,
    val timesChosen: Int,
)

data class FocusSession(
    val id: String,
    val taskId: String?,
    val targetMinutes: Int,
    val status: String,
    val startedAtMs: Long,
    val remainingSec: Int,
)

data class ScrollSummary(
    val total: Int,
    val android: Int,
    val windows: Int,
    val tiktok: Int,
    val ytShorts: Int,
    val igReels: Int,
    val other: Int,
    val durationSec: Int,
)

data class DailyHistoryEntry(
    val scoreDate: String,
    val totalScroll: Int,
    val androidScroll: Int,
    val windowsScroll: Int,
    val tasksCompleted: Int,
    val tasksTotal: Int,
    val dailyExpEarned: Int,
    val dailyExpTarget: Int,
    val flameLevel: FlameLevel,
    val streakState: StreakState,
    val streakCount: Int,
    val frozenDays: Int,
    val mascotState: MascotState,
)

data class CalendarDaySummary(
    val date: String,
    val dayOfMonth: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
    val flameLevel: FlameLevel?,
    val streakState: StreakState?,
    val mascotState: MascotState?,
    val totalScroll: Int,
    val androidScroll: Int,
    val windowsScroll: Int,
    val frozenDays: Int,
    val tasksTotal: Int,
    val tasksCompleted: Int,
    val dailyExpEarned: Int,
    val dailyExpTarget: Int,
    val hasPriorityTask: Boolean,
    val firstTaskTitle: String?,
    val notePreview: String?,
)

data class CalendarMonthPayload(
    val year: Int,
    val month: Int,
    val daysInMonth: Int,
    val firstWeekdayMon0: Int,
    val days: List<CalendarDaySummary>,
)

data class DayDetailPayload(
    val date: String,
    val isToday: Boolean,
    val isFuture: Boolean,
    val score: DailyHistoryEntry?,
    val tasks: List<TaskItem>,
    val note: String,
)

data class UpcomingItem(
    val date: String,
    val kind: String, // "task" | "note"
    val id: String,
    val title: String,
    val difficulty: TaskDifficulty?,
    val expReward: Int,
    val isPriority: Boolean,
    val isCompleted: Boolean,
)

data class StorageSummary(
    val localDbSizeKb: Long,
    val tasksCount: Int,
    val notesCount: Int,
    val xpEntriesCount: Int,
    val cloudFiles: List<CloudFileInfo>,
    val syncedDevices: List<String>,
)

data class PublicSettings(
    val deviceId: String,
    val deviceName: String,
    val dailyScrollLimit: Int,
    val dailyExpTarget: Int,
    val maxFrozenDays: Int,
    val mascotName: String,
    val gdriveConnected: Boolean,
    val gdriveEmail: String,
    val gdriveName: String,
    val gdriveClientId: String,
    val gdriveClientConfigured: Boolean,
    val gdriveEmbeddedClient: Boolean,
    val onboardingCompleted: Boolean,
    val darkTheme: Boolean,
    val lastSyncAt: String?,
)

data class DashboardPayload(
    val todayDate: String,
    val mascotState: MascotState,
    val mascotMicrocopy: String,
    val flameLevel: FlameLevel,
    val streakState: StreakState,
    val streakCount: Int,
    val frozenDays: Int,
    val alertLevel: String, // "none" | "warn_80" | "blocked"
    val rpg: RpgProfileStatus,
    val scroll: ScrollSummary,
    val tasks: List<TaskItem>,
    val todayNote: String,
    val upcoming: List<UpcomingItem>,
    val activeFocus: FocusSession?,
    val suggestions: List<ActivitySuggestion>,
    val highlightedSuggestion: ActivitySuggestion?,
    val history7d: List<DailyHistoryEntry>,
    val storage: StorageSummary,
    val settings: PublicSettings,
)

// [Diubah oleh Gemini - 2026-12-06] Assembler murni kalender bulanan (single-pass dari hasil batch query agar mudah diuji JVM & bebas 31-query loop)
object CalendarMonthAssembler {
    fun assemble(
        year: Int,
        month: Int,
        today: java.time.LocalDate,
        scoreMap: Map<String, DailyHistoryEntry>,
        tasksByDate: Map<String, List<TaskItem>>,
        noteMap: Map<String, String>,
        defaultExpTarget: Int,
    ): CalendarMonthPayload {
        val ym = java.time.YearMonth.of(year, month)
        val firstWeekdayMon0 = ym.atDay(1).dayOfWeek.value - 1
        val days = ArrayList<CalendarDaySummary>(ym.lengthOfMonth())
        for (dom in 1..ym.lengthOfMonth()) {
            val d = ym.atDay(dom)
            val iso = d.toString()
            val sc = scoreMap[iso]
            val dayTasks = tasksByDate[iso].orEmpty()
            val firstPending = dayTasks.firstOrNull { !it.isCompleted } ?: dayTasks.firstOrNull()
            val note = noteMap[iso].orEmpty()
            days.add(
                CalendarDaySummary(
                    date = iso,
                    dayOfMonth = dom,
                    isToday = d == today,
                    isFuture = d.isAfter(today),
                    flameLevel = sc?.flameLevel,
                    streakState = sc?.streakState,
                    mascotState = sc?.mascotState,
                    totalScroll = sc?.totalScroll ?: 0,
                    androidScroll = sc?.androidScroll ?: 0,
                    windowsScroll = sc?.windowsScroll ?: 0,
                    frozenDays = sc?.frozenDays ?: 0,
                    tasksTotal = dayTasks.size,
                    tasksCompleted = dayTasks.count { it.isCompleted },
                    dailyExpEarned = sc?.dailyExpEarned ?: 0,
                    dailyExpTarget = sc?.dailyExpTarget ?: defaultExpTarget,
                    hasPriorityTask = dayTasks.any { it.isPriority && !it.isCompleted },
                    firstTaskTitle = firstPending?.title,
                    notePreview = note.lineSequence().firstOrNull()?.trim()?.take(42)?.ifBlank { null },
                )
            )
        }
        return CalendarMonthPayload(year, month, ym.lengthOfMonth(), firstWeekdayMon0, days)
    }
}
