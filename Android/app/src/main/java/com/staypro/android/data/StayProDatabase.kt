// [Diubah oleh Gemini - 2026-12-06] Database SQLite lokal-pertama Stay Pro Android (skema, RPG anti-exploit, soft-delete, backup JSON, & sync Google Drive 1:1 dengan Windows db.rs)
package com.staypro.android.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Build
import com.staypro.android.BuildConfig
import com.staypro.android.engine.*
import kotlinx.serialization.encodeToString
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

class StayProDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    private val dbFile: File = context.applicationContext.getDatabasePath(DB_NAME)

    @Volatile
    private var seeded: Boolean = false

    companion object {
        private const val DB_NAME = "stay-pro-android.db"
        private const val DB_VERSION = 1
        private val BUCKET_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:00:00'Z'")
    }

    // [Diubah oleh Gemini - 2026-12-06] Hindari SQLite I/O sinkron di constructor (main thread); inisialisasi default dijalankan lazy saat akses IO pertama
    @Synchronized
    fun ensureInitialized() {
        if (seeded) return
        seedDefaultsIfEmpty(writableDatabase)
        seeded = true
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS settings (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS scroll_buckets (
                platform TEXT NOT NULL,
                bucket_hour TEXT NOT NULL,
                scroll_count INTEGER NOT NULL DEFAULT 0,
                duration_sec INTEGER NOT NULL DEFAULT 0,
                source_os TEXT NOT NULL DEFAULT 'android',
                PRIMARY KEY (platform, bucket_hour, source_os)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tasks (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                notes TEXT,
                scheduled_date TEXT NOT NULL,
                difficulty TEXT NOT NULL DEFAULT 'sedang',
                exp_reward INTEGER NOT NULL DEFAULT 30,
                is_priority INTEGER NOT NULL DEFAULT 0,
                is_completed INTEGER NOT NULL DEFAULT 0,
                completed_at TEXT,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                deleted_at TEXT
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_notes (
                note_date TEXT PRIMARY KEY,
                content TEXT NOT NULL DEFAULT '',
                updated_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS focus_sessions (
                id TEXT PRIMARY KEY,
                task_id TEXT,
                target_minutes INTEGER NOT NULL,
                status TEXT NOT NULL,
                started_at_ms INTEGER NOT NULL,
                ended_at_ms INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS activity_suggestions (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                exp_reward INTEGER NOT NULL DEFAULT 15,
                times_chosen INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS xp_ledger (
                id TEXT PRIMARY KEY,
                source_type TEXT NOT NULL,
                source_id TEXT NOT NULL,
                title TEXT NOT NULL,
                exp_amount INTEGER NOT NULL,
                earned_date TEXT NOT NULL,
                created_at TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS daily_scores (
                score_date TEXT PRIMARY KEY,
                total_scroll INTEGER NOT NULL DEFAULT 0,
                android_scroll INTEGER NOT NULL DEFAULT 0,
                windows_scroll INTEGER NOT NULL DEFAULT 0,
                tasks_completed INTEGER NOT NULL DEFAULT 0,
                tasks_total INTEGER NOT NULL DEFAULT 0,
                daily_exp_earned INTEGER NOT NULL DEFAULT 0,
                daily_exp_target INTEGER NOT NULL DEFAULT 100,
                flame_level TEXT NOT NULL,
                streak_state TEXT NOT NULL,
                streak_count INTEGER NOT NULL DEFAULT 0,
                frozen_days INTEGER NOT NULL DEFAULT 0,
                mascot_state TEXT NOT NULL
            )
            """.trimIndent()
        )
        seedDefaultsIfEmpty(db)
        seeded = true
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    private fun seedDefaultsIfEmpty(db: SQLiteDatabase) {
        val defaultDeviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
            .trim()
            .ifBlank { "Android-Phone" }
            .take(40)

        val defaults = listOf(
            "device_id" to "and-${UUID.randomUUID().toString().take(12)}",
            "device_name" to defaultDeviceName,
            "daily_scroll_limit" to "40",
            "daily_exp_target" to DEFAULT_DAILY_EXP_TARGET.toString(),
            "max_frozen_days" to DEFAULT_MAX_FROZEN_DAYS.toString(),
            "mascot_name" to "Sora",
            "onboarding_completed" to "false",
            "dark_theme" to "true",
            "settings_updated_at" to Instant.now().toString(),
        )
        for ((k, v) in defaults) {
            db.execSQL(
                "INSERT OR IGNORE INTO settings (key, value) VALUES (?, ?)",
                arrayOf(k, v),
            )
        }

        val sugCount = queryInt(db, "SELECT COUNT(*) FROM activity_suggestions")
        if (sugCount == 0) {
            val starters = listOf(
                Triple("Push-up atau peregangan ringan selama 5 menit", "fisik", 15),
                Triple("Jalan keluar menghirup udara segar 10 menit tanpa HP", "fisik", 25),
                Triple("Baca 5 halaman buku atau catatan belajar", "belajar", 20),
                Triple("Minum segelas air dan rapikan meja kerja", "istirahat", 10),
                Triple("Latihan satu hobi baru selama 15 menit", "hobi", 30),
            )
            for ((title, cat, exp) in starters) {
                val cv = ContentValues().apply {
                    put("id", "sug-${UUID.randomUUID().toString().take(10)}")
                    put("title", title)
                    put("category", cat)
                    put("exp_reward", exp)
                    put("times_chosen", 0)
                }
                db.insert("activity_suggestions", null, cv)
            }
        }
    }

    private fun queryInt(db: SQLiteDatabase, sql: String, args: Array<String> = emptyArray()): Int {
        db.rawQuery(sql, args).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    @Synchronized
    fun getSetting(key: String, default: String = ""): String {
        readableDatabase.rawQuery("SELECT value FROM settings WHERE key = ?", arrayOf(key)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else default
        }
    }

    @Synchronized
    fun setSetting(key: String, value: String) {
        val cv = ContentValues().apply {
            put("key", key)
            put("value", value)
        }
        writableDatabase.insertWithOnConflict("settings", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun todayLocalIso(): String = LocalDate.now().toString()

    private fun utcRangeForLocalDate(date: LocalDate): Pair<String, String> {
        val zone = ZoneId.systemDefault()
        val startUtc = date.atStartOfDay(zone).withZoneSameInstant(ZoneOffset.UTC)
        val endUtc = startUtc.plusHours(24)
        return startUtc.format(BUCKET_FMT) to endUtc.format(BUCKET_FMT)
    }

    fun currentBucketHourUtc(): String =
        ZonedDateTime.now(ZoneOffset.UTC).format(BUCKET_FMT)

    @Synchronized
    fun recordAndroidScroll(
        platform: String,
        deltaScroll: Int = 1,
        deltaSec: Int = 8,
        bucketHour: String = currentBucketHourUtc(),
    ): ScrollSummary {
        val db = writableDatabase
        val safeDelta = deltaScroll.coerceAtLeast(1)
        val safeSec = deltaSec.coerceAtLeast(0)
        db.execSQL(
            """
            INSERT INTO scroll_buckets (platform, bucket_hour, scroll_count, duration_sec, source_os)
            VALUES (?, ?, ?, ?, 'android')
            ON CONFLICT(platform, bucket_hour, source_os) DO UPDATE SET
                scroll_count = scroll_count + excluded.scroll_count,
                duration_sec = duration_sec + excluded.duration_sec
            """.trimIndent(),
            arrayOf<Any>(platform, bucketHour, safeDelta, safeSec),
        )
        recomputeDay(todayLocalIso())
        return scrollSummaryForDate(LocalDate.now())
    }

    @Synchronized
    fun scrollSummaryForDate(date: LocalDate): ScrollSummary {
        val (startStr, endStr) = utcRangeForLocalDate(date)
        var androidTotal = 0
        var windowsTotal = 0
        var tiktok = 0
        var shorts = 0
        var reels = 0
        var other = 0
        var duration = 0

        readableDatabase.rawQuery(
            """
            SELECT platform, source_os, SUM(scroll_count), SUM(duration_sec)
            FROM scroll_buckets
            WHERE bucket_hour >= ? AND bucket_hour < ?
            GROUP BY platform, source_os
            """.trimIndent(),
            arrayOf(startStr, endStr),
        ).use { c ->
            while (c.moveToNext()) {
                val plat = c.getString(0)
                val os = c.getString(1)
                val cnt = c.getInt(2)
                val dur = c.getInt(3)
                if (os.equals("windows", ignoreCase = true)) windowsTotal += cnt else androidTotal += cnt
                when (plat) {
                    "tiktok" -> tiktok += cnt
                    "yt_shorts" -> shorts += cnt
                    "ig_reels" -> reels += cnt
                    else -> other += cnt
                }
                duration += dur
            }
        }
        return ScrollSummary(
            total = androidTotal + windowsTotal,
            android = androidTotal,
            windows = windowsTotal,
            tiktok = tiktok,
            ytShorts = shorts,
            igReels = reels,
            other = other,
            durationSec = duration,
        )
    }

    @Synchronized
    fun getRpgStatusForDate(dateIso: String): RpgProfileStatus {
        val db = readableDatabase
        val totalExp = queryInt(db, "SELECT COALESCE(SUM(exp_amount), 0) FROM xp_ledger")
        var taskExp = 0
        var actExp = 0
        var focusExp = 0
        db.rawQuery(
            "SELECT source_type, COALESCE(SUM(exp_amount), 0) FROM xp_ledger WHERE earned_date = ? GROUP BY source_type",
            arrayOf(dateIso),
        ).use { c ->
            while (c.moveToNext()) {
                when (c.getString(0)) {
                    "task" -> taskExp = c.getInt(1)
                    "activity" -> actExp = c.getInt(1)
                    "focus" -> focusExp = c.getInt(1)
                }
            }
        }
        val target = getSetting("daily_exp_target", "100").toIntOrNull() ?: DEFAULT_DAILY_EXP_TARGET
        return RpgEngine.buildRpgStatus(totalExp, taskExp, actExp, focusExp, target)
    }

    @Synchronized
    fun addTask(
        title: String,
        isPriority: Boolean,
        scheduledDate: String = todayLocalIso(),
        difficulty: TaskDifficulty = TaskDifficulty.SEDANG,
        expReward: Int? = null,
    ): TaskItem {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Judul quest tidak boleh kosong" }
        val nowIso = Instant.now().toString()
        val id = "task-${UUID.randomUUID().toString().take(12)}"
        val reward = RpgEngine.clampExpReward(expReward, difficulty.defaultExp)
        val cv = ContentValues().apply {
            put("id", id)
            put("title", cleanTitle)
            put("scheduled_date", scheduledDate)
            put("difficulty", difficulty.id)
            put("exp_reward", reward)
            put("is_priority", if (isPriority) 1 else 0)
            put("is_completed", 0)
            put("created_at", nowIso)
            put("updated_at", nowIso)
        }
        writableDatabase.insert("tasks", null, cv)
        if (scheduledDate <= todayLocalIso()) {
            recomputeDay(scheduledDate)
        }
        return TaskItem(
            id = id,
            title = cleanTitle,
            scheduledDate = scheduledDate,
            difficulty = difficulty,
            expReward = reward,
            isPriority = isPriority,
            isCompleted = false,
        )
    }

    @Synchronized
    fun toggleTask(taskId: String): XpActionResult {
        val db = writableDatabase
        val before = getRpgStatusForDate(todayLocalIso())
        var title = ""
        var scheduledDate = todayLocalIso()
        var reward = 30
        var wasDone = false

        db.rawQuery(
            "SELECT title, scheduled_date, exp_reward, is_completed FROM tasks WHERE id = ? AND deleted_at IS NULL",
            arrayOf(taskId),
        ).use { c ->
            if (!c.moveToFirst()) {
                return XpActionResult(false, 0, false, before.level, before.title, before.rankBadge)
            }
            title = c.getString(0)
            scheduledDate = c.getString(1)
            reward = c.getInt(2)
            wasDone = c.getInt(3) == 1
        }

        val nowDone = !wasDone
        val nowIso = Instant.now().toString()
        val cv = ContentValues().apply {
            put("is_completed", if (nowDone) 1 else 0)
            if (nowDone) put("completed_at", nowIso) else putNull("completed_at")
            put("updated_at", nowIso)
        }
        db.update("tasks", cv, "id = ?", arrayOf(taskId))

        // Anti-exploit XP ledger: hapus entri lama, tambah baru hanya jika selesai
        db.delete("xp_ledger", "source_type = 'task' AND source_id = ?", arrayOf(taskId))
        val expDelta = if (nowDone) {
            val xpCv = ContentValues().apply {
                put("id", "xp-task-$taskId")
                put("source_type", "task")
                put("source_id", taskId)
                put("title", title)
                put("exp_amount", reward)
                put("earned_date", todayLocalIso())
                put("created_at", nowIso)
            }
            db.insertWithOnConflict("xp_ledger", null, xpCv, SQLiteDatabase.CONFLICT_REPLACE)
            reward
        } else {
            -reward
        }

        if (scheduledDate <= todayLocalIso()) recomputeDay(scheduledDate)
        recomputeDay(todayLocalIso())

        val after = getRpgStatusForDate(todayLocalIso())
        return XpActionResult(
            isCompleted = nowDone,
            expDelta = expDelta,
            leveledUp = after.level > before.level,
            newLevel = after.level,
            newTitle = after.title,
            newRank = after.rankBadge,
        )
    }

    @Synchronized
    fun deleteTask(taskId: String) {
        val db = writableDatabase
        val nowIso = Instant.now().toString()
        val cv = ContentValues().apply {
            put("deleted_at", nowIso)
            put("updated_at", nowIso)
        }
        db.update("tasks", cv, "id = ?", arrayOf(taskId))
        db.delete("xp_ledger", "source_type = 'task' AND source_id = ?", arrayOf(taskId))
        recomputeDay(todayLocalIso())
    }

    @Synchronized
    fun saveDayNote(dateIso: String, content: String): String {
        val clean = content.trim()
        val nowIso = Instant.now().toString()
        val cv = ContentValues().apply {
            put("note_date", dateIso)
            put("content", clean)
            put("updated_at", nowIso)
        }
        writableDatabase.insertWithOnConflict("daily_notes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        return clean
    }

    @Synchronized
    fun addSuggestion(title: String, category: String, expReward: Int): ActivitySuggestion {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "Judul aktivitas tidak boleh kosong" }
        val id = "sug-${UUID.randomUUID().toString().take(10)}"
        val reward = RpgEngine.clampExpReward(expReward, DEFAULT_ACTIVITY_EXP)
        val cv = ContentValues().apply {
            put("id", id)
            put("title", clean)
            put("category", category.trim().ifBlank { "hobi" })
            put("exp_reward", reward)
            put("times_chosen", 0)
        }
        writableDatabase.insert("activity_suggestions", null, cv)
        return ActivitySuggestion(id, clean, category, reward, 0)
    }

    @Synchronized
    fun chooseSuggestion(id: String): XpActionResult {
        val db = writableDatabase
        val before = getRpgStatusForDate(todayLocalIso())
        var title = ""
        var reward = DEFAULT_ACTIVITY_EXP
        db.rawQuery("SELECT title, exp_reward FROM activity_suggestions WHERE id = ?", arrayOf(id)).use { c ->
            if (!c.moveToFirst()) {
                return XpActionResult(false, 0, false, before.level, before.title, before.rankBadge)
            }
            title = c.getString(0)
            reward = c.getInt(1)
        }
        db.execSQL("UPDATE activity_suggestions SET times_chosen = times_chosen + 1 WHERE id = ?", arrayOf(id))
        val nowIso = Instant.now().toString()
        val xpCv = ContentValues().apply {
            put("id", "xp-act-${UUID.randomUUID().toString().take(10)}")
            put("source_type", "activity")
            put("source_id", id)
            put("title", title)
            put("exp_amount", reward)
            put("earned_date", todayLocalIso())
            put("created_at", nowIso)
        }
        db.insert("xp_ledger", null, xpCv)
        recomputeDay(todayLocalIso())
        val after = getRpgStatusForDate(todayLocalIso())
        return XpActionResult(
            isCompleted = true,
            expDelta = reward,
            leveledUp = after.level > before.level,
            newLevel = after.level,
            newTitle = after.title,
            newRank = after.rankBadge,
        )
    }

    @Synchronized
    fun startFocus(targetMinutes: Int, taskId: String? = null): FocusSession {
        val db = writableDatabase
        val nowMs = System.currentTimeMillis()
        // Batalkan sesi fokus lama jika ada
        db.execSQL("UPDATE focus_sessions SET status = 'cancelled', ended_at_ms = ? WHERE status = 'active'", arrayOf(nowMs))
        val mins = targetMinutes.coerceIn(1, 240)
        val id = "foc-${UUID.randomUUID().toString().take(10)}"
        val cv = ContentValues().apply {
            put("id", id)
            if (taskId != null) put("task_id", taskId) else putNull("task_id")
            put("target_minutes", mins)
            put("status", "active")
            put("started_at_ms", nowMs)
        }
        db.insert("focus_sessions", null, cv)
        return FocusSession(id, taskId, mins, "active", nowMs, mins * 60)
    }

    @Synchronized
    fun getActiveFocus(): FocusSession? {
        val db = readableDatabase
        db.rawQuery(
            "SELECT id, task_id, target_minutes, status, started_at_ms FROM focus_sessions WHERE status = 'active' ORDER BY started_at_ms DESC LIMIT 1",
            emptyArray(),
        ).use { c ->
            if (!c.moveToFirst()) return null
            val id = c.getString(0)
            val taskId = if (c.isNull(1)) null else c.getString(1)
            val mins = c.getInt(2)
            val status = c.getString(3)
            val startedMs = c.getLong(4)
            val elapsedSec = ((System.currentTimeMillis() - startedMs) / 1000L).toInt().coerceAtLeast(0)
            val remaining = (mins * 60 - elapsedSec).coerceAtLeast(0)
            if (remaining == 0) {
                finishFocus(completed = true)
                return null
            }
            return FocusSession(id, taskId, mins, status, startedMs, remaining)
        }
    }

    @Synchronized
    fun finishFocus(completed: Boolean): XpActionResult {
        val db = writableDatabase
        val before = getRpgStatusForDate(todayLocalIso())
        var activeId: String? = null
        var mins = 25
        db.rawQuery(
            "SELECT id, target_minutes FROM focus_sessions WHERE status = 'active' ORDER BY started_at_ms DESC LIMIT 1",
            emptyArray(),
        ).use { c ->
            if (c.moveToFirst()) {
                activeId = c.getString(0)
                mins = c.getInt(1)
            }
        }
        if (activeId == null) {
            return XpActionResult(false, 0, false, before.level, before.title, before.rankBadge)
        }

        val nowMs = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("status", if (completed) "completed" else "cancelled")
            put("ended_at_ms", nowMs)
        }
        db.update("focus_sessions", cv, "id = ?", arrayOf(activeId))

        var delta = 0
        if (completed) {
            val reward = RpgEngine.focusExpReward(mins)
            val xpCv = ContentValues().apply {
                put("id", "xp-foc-$activeId")
                put("source_type", "focus")
                put("source_id", activeId)
                put("title", "Focus Mode $mins menit")
                put("exp_amount", reward)
                put("earned_date", todayLocalIso())
                put("created_at", Instant.now().toString())
            }
            db.insertWithOnConflict("xp_ledger", null, xpCv, SQLiteDatabase.CONFLICT_REPLACE)
            delta = reward
            recomputeDay(todayLocalIso())
        }

        val after = getRpgStatusForDate(todayLocalIso())
        return XpActionResult(
            isCompleted = completed,
            expDelta = delta,
            leveledUp = after.level > before.level,
            newLevel = after.level,
            newTitle = after.title,
            newRank = after.rankBadge,
        )
    }

    @Synchronized
    fun updateLimits(dailyScrollLimit: Int, dailyExpTarget: Int, deviceName: String) {
        setSetting("daily_scroll_limit", dailyScrollLimit.coerceIn(0, 5000).toString())
        setSetting("daily_exp_target", dailyExpTarget.coerceIn(10, 10_000).toString())
        if (deviceName.isNotBlank()) setSetting("device_name", deviceName.trim())
        setSetting("settings_updated_at", Instant.now().toString())
        recomputeDay(todayLocalIso())
    }

    @Synchronized
    fun updateDailyExpTarget(dailyExpTarget: Int) {
        setSetting("daily_exp_target", dailyExpTarget.coerceIn(10, 10_000).toString())
        setSetting("settings_updated_at", Instant.now().toString())
        recomputeDay(todayLocalIso())
    }

    @Synchronized
    fun completeOnboarding(dailyScrollLimit: Int, dailyExpTarget: Int) {
        setSetting("daily_scroll_limit", dailyScrollLimit.coerceIn(0, 5000).toString())
        setSetting("daily_exp_target", dailyExpTarget.coerceIn(10, 10_000).toString())
        setSetting("onboarding_completed", "true")
        setSetting("settings_updated_at", Instant.now().toString())
        recomputeDay(todayLocalIso())
    }

    @Synchronized
    fun recomputeDay(dateIso: String) {
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return
        if (date.isAfter(LocalDate.now())) return

        val db = writableDatabase
        val scroll = scrollSummaryForDate(date)
        val limit = getSetting("daily_scroll_limit", "40").toIntOrNull() ?: 40
        val expTarget = getSetting("daily_exp_target", "100").toIntOrNull() ?: DEFAULT_DAILY_EXP_TARGET
        val maxFrozen = getSetting("max_frozen_days", "3").toIntOrNull() ?: DEFAULT_MAX_FROZEN_DAYS

        val tasksTotal = queryInt(
            db,
            "SELECT COUNT(*) FROM tasks WHERE scheduled_date = ? AND deleted_at IS NULL",
            arrayOf(dateIso),
        )
        val tasksDone = queryInt(
            db,
            "SELECT COUNT(*) FROM tasks WHERE scheduled_date = ? AND is_completed = 1 AND deleted_at IS NULL",
            arrayOf(dateIso),
        )
        val dailyExp = queryInt(
            db,
            "SELECT COALESCE(SUM(exp_amount), 0) FROM xp_ledger WHERE earned_date = ?",
            arrayOf(dateIso),
        )
        val startMs = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val focusDone = queryInt(
            db,
            "SELECT COUNT(*) FROM focus_sessions WHERE status = 'completed' AND started_at_ms >= ? AND started_at_ms < ?",
            arrayOf(startMs.toString(), endMs.toString()),
        )

        val prevDate = date.minusDays(1).toString()
        var prevStreak = 0
        var prevFrozen = 0
        db.rawQuery(
            "SELECT streak_count, frozen_days FROM daily_scores WHERE score_date = ?",
            arrayOf(prevDate),
        ).use { c ->
            if (c.moveToFirst()) {
                prevStreak = c.getInt(0)
                prevFrozen = c.getInt(1)
            }
        }

        val flame = StreakEngine.evaluateFlame(
            DayMetrics(
                totalScroll = scroll.total,
                dailyScrollLimit = limit,
                tasksTotal = tasksTotal,
                tasksCompleted = tasksDone,
                focusSessionsCompleted = focusDone,
                dailyExpEarned = dailyExp,
                dailyExpTarget = expTarget,
            )
        )
        val ev = StreakEngine.transitionStreak(StreakSnapshot(prevStreak, prevFrozen), flame, maxFrozen)

        val cv = ContentValues().apply {
            put("score_date", dateIso)
            put("total_scroll", scroll.total)
            put("android_scroll", scroll.android)
            put("windows_scroll", scroll.windows)
            put("tasks_completed", tasksDone)
            put("tasks_total", tasksTotal)
            put("daily_exp_earned", dailyExp)
            put("daily_exp_target", expTarget)
            put("flame_level", ev.flameLevel.id)
            put("streak_state", ev.streakState.id)
            put("streak_count", ev.streakCount)
            put("frozen_days", ev.frozenDays)
            put("mascot_state", ev.mascotState.id)
        }
        db.insertWithOnConflict("daily_scores", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun getTasksForDate(dateIso: String): List<TaskItem> {
        val list = mutableListOf<TaskItem>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, notes, scheduled_date, difficulty, exp_reward, is_priority, is_completed, completed_at
            FROM tasks
            WHERE scheduled_date = ? AND deleted_at IS NULL
            ORDER BY is_completed ASC, is_priority DESC, created_at DESC
            """.trimIndent(),
            arrayOf(dateIso),
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    TaskItem(
                        id = c.getString(0),
                        title = c.getString(1),
                        notes = if (c.isNull(2)) null else c.getString(2),
                        scheduledDate = c.getString(3),
                        difficulty = TaskDifficulty.fromStrLossy(c.getString(4)),
                        expReward = c.getInt(5),
                        isPriority = c.getInt(6) == 1,
                        isCompleted = c.getInt(7) == 1,
                        completedAt = if (c.isNull(8)) null else c.getString(8),
                    )
                )
            }
        }
        return list
    }

    @Synchronized
    fun getSuggestions(): List<ActivitySuggestion> {
        val list = mutableListOf<ActivitySuggestion>()
        readableDatabase.rawQuery(
            "SELECT id, title, category, exp_reward, times_chosen FROM activity_suggestions ORDER BY times_chosen ASC, title ASC",
            emptyArray(),
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    ActivitySuggestion(
                        id = c.getString(0),
                        title = c.getString(1),
                        category = c.getString(2),
                        expReward = c.getInt(3),
                        timesChosen = c.getInt(4),
                    )
                )
            }
        }
        return list
    }

    @Synchronized
    fun getDayNote(dateIso: String): String {
        readableDatabase.rawQuery(
            "SELECT content FROM daily_notes WHERE note_date = ?",
            arrayOf(dateIso),
        ).use { c ->
            return if (c.moveToFirst()) c.getString(0) else ""
        }
    }

    @Synchronized
    fun getUpcoming(limit: Int = 10): List<UpcomingItem> {
        val today = todayLocalIso()
        val items = mutableListOf<UpcomingItem>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, scheduled_date, difficulty, exp_reward, is_priority, is_completed
            FROM tasks
            WHERE scheduled_date > ? AND deleted_at IS NULL
            ORDER BY scheduled_date ASC, is_priority DESC
            """.trimIndent(),
            arrayOf(today),
        ).use { c ->
            while (c.moveToNext()) {
                items.add(
                    UpcomingItem(
                        date = c.getString(2),
                        kind = "task",
                        id = c.getString(0),
                        title = c.getString(1),
                        difficulty = TaskDifficulty.fromStrLossy(c.getString(3)),
                        expReward = c.getInt(4),
                        isPriority = c.getInt(5) == 1,
                        isCompleted = c.getInt(6) == 1,
                    )
                )
            }
        }
        readableDatabase.rawQuery(
            "SELECT note_date, content FROM daily_notes WHERE note_date > ? AND TRIM(content) != '' ORDER BY note_date ASC",
            arrayOf(today),
        ).use { c ->
            while (c.moveToNext()) {
                val d = c.getString(0)
                val firstLine = c.getString(1).lineSequence().firstOrNull().orEmpty().take(120)
                items.add(
                    UpcomingItem(
                        date = d,
                        kind = "note",
                        id = "note-$d",
                        title = firstLine,
                        difficulty = null,
                        expReward = 0,
                        isPriority = false,
                        isCompleted = false,
                    )
                )
            }
        }
        return items.sortedWith(compareBy<UpcomingItem> { it.date }.thenBy { it.kind }).take(limit)
    }

    @Synchronized
    fun getHistoryDays(days: Int = 7): List<DailyHistoryEntry> {
        val today = LocalDate.now()
        val scoreMap = HashMap<String, DailyHistoryEntry>()
        val startIso = today.minusDays((days - 1).toLong()).toString()
        readableDatabase.rawQuery(
            """
            SELECT score_date, total_scroll, android_scroll, windows_scroll,
                   tasks_completed, tasks_total, daily_exp_earned, daily_exp_target,
                   flame_level, streak_state, streak_count, frozen_days, mascot_state
            FROM daily_scores
            WHERE score_date >= ?
            ORDER BY score_date ASC
            """.trimIndent(),
            arrayOf(startIso),
        ).use { c ->
            while (c.moveToNext()) {
                val entry = DailyHistoryEntry(
                    scoreDate = c.getString(0),
                    totalScroll = c.getInt(1),
                    androidScroll = c.getInt(2),
                    windowsScroll = c.getInt(3),
                    tasksCompleted = c.getInt(4),
                    tasksTotal = c.getInt(5),
                    dailyExpEarned = c.getInt(6),
                    dailyExpTarget = c.getInt(7),
                    flameLevel = FlameLevel.fromStrLossy(c.getString(8)),
                    streakState = StreakState.fromStrLossy(c.getString(9)),
                    streakCount = c.getInt(10),
                    frozenDays = c.getInt(11),
                    mascotState = MascotState.fromStrLossy(c.getString(12)),
                )
                scoreMap[entry.scoreDate] = entry
            }
        }

        val expTarget = getSetting("daily_exp_target", "100").toIntOrNull() ?: DEFAULT_DAILY_EXP_TARGET
        val result = mutableListOf<DailyHistoryEntry>()
        for (offset in (days - 1) downTo 0) {
            val d = today.minusDays(offset.toLong())
            val iso = d.toString()
            result.add(
                scoreMap[iso] ?: run {
                    val sc = scrollSummaryForDate(d)
                    DailyHistoryEntry(
                        scoreDate = iso,
                        totalScroll = sc.total,
                        androidScroll = sc.android,
                        windowsScroll = sc.windows,
                        tasksCompleted = 0,
                        tasksTotal = 0,
                        dailyExpEarned = 0,
                        dailyExpTarget = expTarget,
                        flameLevel = FlameLevel.API_SEDANG,
                        streakState = StreakState.ACTIVE,
                        streakCount = 0,
                        frozenDays = 0,
                        mascotState = MascotState.MASCOT_NORMAL,
                    )
                }
            )
        }
        return result
    }

    @Synchronized
    fun getCalendarMonth(year: Int, month: Int): CalendarMonthPayload {
        val ym = YearMonth.of(year, month)
        val today = LocalDate.now()
        val firstDay = ym.atDay(1)
        val firstWeekdayMon0 = firstDay.dayOfWeek.value - 1
        val startIso = firstDay.toString()
        val endIso = ym.atEndOfMonth().toString()

        val scoreMap = HashMap<String, DailyHistoryEntry>()
        readableDatabase.rawQuery(
            """
            SELECT score_date, total_scroll, android_scroll, windows_scroll,
                   tasks_completed, tasks_total, daily_exp_earned, daily_exp_target,
                   flame_level, streak_state, streak_count, frozen_days, mascot_state
            FROM daily_scores
            WHERE score_date >= ? AND score_date <= ?
            """.trimIndent(),
            arrayOf(startIso, endIso),
        ).use { c ->
            while (c.moveToNext()) {
                val entry = DailyHistoryEntry(
                    scoreDate = c.getString(0),
                    totalScroll = c.getInt(1),
                    androidScroll = c.getInt(2),
                    windowsScroll = c.getInt(3),
                    tasksCompleted = c.getInt(4),
                    tasksTotal = c.getInt(5),
                    dailyExpEarned = c.getInt(6),
                    dailyExpTarget = c.getInt(7),
                    flameLevel = FlameLevel.fromStrLossy(c.getString(8)),
                    streakState = StreakState.fromStrLossy(c.getString(9)),
                    streakCount = c.getInt(10),
                    frozenDays = c.getInt(11),
                    mascotState = MascotState.fromStrLossy(c.getString(12)),
                )
                scoreMap[entry.scoreDate] = entry
            }
        }

        val noteMap = HashMap<String, String>()
        readableDatabase.rawQuery(
            "SELECT note_date, content FROM daily_notes WHERE note_date >= ? AND note_date <= ? AND TRIM(content) != ''",
            arrayOf(startIso, endIso),
        ).use { c ->
            while (c.moveToNext()) noteMap[c.getString(0)] = c.getString(1)
        }

        // [Diubah oleh Gemini - 2026-12-06] Batch 1 query rentang bulan (menggantikan 31 query per hari) untuk memangkas latency cold start & kalender
        val tasksByDate = HashMap<String, MutableList<TaskItem>>()
        readableDatabase.rawQuery(
            """
            SELECT id, title, notes, scheduled_date, difficulty, exp_reward, is_priority, is_completed, completed_at
            FROM tasks
            WHERE scheduled_date >= ? AND scheduled_date <= ? AND deleted_at IS NULL
            ORDER BY scheduled_date ASC, is_completed ASC, is_priority DESC, created_at DESC
            """.trimIndent(),
            arrayOf(startIso, endIso),
        ).use { c ->
            while (c.moveToNext()) {
                val item = TaskItem(
                    id = c.getString(0),
                    title = c.getString(1),
                    notes = if (c.isNull(2)) null else c.getString(2),
                    scheduledDate = c.getString(3),
                    difficulty = TaskDifficulty.fromStrLossy(c.getString(4)),
                    expReward = c.getInt(5),
                    isPriority = c.getInt(6) == 1,
                    isCompleted = c.getInt(7) == 1,
                    completedAt = if (c.isNull(8)) null else c.getString(8),
                )
                tasksByDate.getOrPut(item.scheduledDate) { mutableListOf() }.add(item)
            }
        }

        val expTarget = getSetting("daily_exp_target", "100").toIntOrNull() ?: DEFAULT_DAILY_EXP_TARGET
        return CalendarMonthAssembler.assemble(
            year = year,
            month = month,
            today = today,
            scoreMap = scoreMap,
            tasksByDate = tasksByDate,
            noteMap = noteMap,
            defaultExpTarget = expTarget,
        )
    }

    @Synchronized
    fun getDayDetail(dateIso: String): DayDetailPayload {
        val date = LocalDate.parse(dateIso)
        val today = LocalDate.now()
        var score: DailyHistoryEntry? = null
        readableDatabase.rawQuery(
            """
            SELECT score_date, total_scroll, android_scroll, windows_scroll,
                   tasks_completed, tasks_total, daily_exp_earned, daily_exp_target,
                   flame_level, streak_state, streak_count, frozen_days, mascot_state
            FROM daily_scores WHERE score_date = ?
            """.trimIndent(),
            arrayOf(dateIso),
        ).use { c ->
            if (c.moveToFirst()) {
                score = DailyHistoryEntry(
                    scoreDate = c.getString(0),
                    totalScroll = c.getInt(1),
                    androidScroll = c.getInt(2),
                    windowsScroll = c.getInt(3),
                    tasksCompleted = c.getInt(4),
                    tasksTotal = c.getInt(5),
                    dailyExpEarned = c.getInt(6),
                    dailyExpTarget = c.getInt(7),
                    flameLevel = FlameLevel.fromStrLossy(c.getString(8)),
                    streakState = StreakState.fromStrLossy(c.getString(9)),
                    streakCount = c.getInt(10),
                    frozenDays = c.getInt(11),
                    mascotState = MascotState.fromStrLossy(c.getString(12)),
                )
            }
        }
        return DayDetailPayload(
            date = dateIso,
            isToday = date == today,
            isFuture = date.isAfter(today),
            score = score,
            tasks = getTasksForDate(dateIso),
            note = getDayNote(dateIso),
        )
    }

    @Synchronized
    fun getStorageSummary(): StorageSummary {
        val db = readableDatabase
        val sizeKb = if (dbFile.exists()) (dbFile.length() / 1024L).coerceAtLeast(1L) else 1L
        val tasksCount = queryInt(db, "SELECT COUNT(*) FROM tasks WHERE deleted_at IS NULL")
        val notesCount = queryInt(db, "SELECT COUNT(*) FROM daily_notes WHERE TRIM(content) != ''")
        val xpCount = queryInt(db, "SELECT COUNT(*) FROM xp_ledger")
        val cloudFilesJson = getSetting("gdrive_cloud_files_json", "[]")
        val cloudFiles = runCatching {
            StayProJson.decodeFromString<List<CloudFileInfo>>(cloudFilesJson)
        }.getOrDefault(emptyList())
        val devicesJson = getSetting("gdrive_synced_devices_json", "[]")
        val devices = runCatching {
            StayProJson.decodeFromString<List<String>>(devicesJson)
        }.getOrDefault(emptyList())
        return StorageSummary(sizeKb, tasksCount, notesCount, xpCount, cloudFiles, devices)
    }

    @Synchronized
    fun getPublicSettings(): PublicSettings {
        val savedCid = getSetting("gdrive_client_id").trim()
        val embCid = BuildConfig.GOOGLE_CLIENT_ID.trim()
        val configured = savedCid.isNotEmpty() || embCid.isNotEmpty()
        val connected = getSetting("gdrive_refresh_token").isNotBlank() && getSetting("gdrive_email").isNotBlank()
        val onboardingDone = getSetting("onboarding_completed") == "true" || connected
        return PublicSettings(
            deviceId = getSetting("device_id"),
            deviceName = getSetting("device_name", "Android-Phone"),
            dailyScrollLimit = getSetting("daily_scroll_limit", "40").toIntOrNull() ?: 40,
            dailyExpTarget = getSetting("daily_exp_target", "100").toIntOrNull() ?: DEFAULT_DAILY_EXP_TARGET,
            maxFrozenDays = getSetting("max_frozen_days", "3").toIntOrNull() ?: DEFAULT_MAX_FROZEN_DAYS,
            mascotName = getSetting("mascot_name", "Sora"),
            gdriveConnected = connected,
            gdriveEmail = getSetting("gdrive_email"),
            gdriveName = getSetting("gdrive_name"),
            gdriveClientId = savedCid,
            gdriveClientConfigured = configured,
            gdriveEmbeddedClient = embCid.isNotEmpty(),
            onboardingCompleted = onboardingDone,
            darkTheme = getSetting("dark_theme", "true") != "false",
            lastSyncAt = getSetting("last_sync_at").ifBlank { null },
        )
    }

    @Synchronized
    fun getDashboard(justCompletedTask: Boolean = false): DashboardPayload {
        ensureInitialized()
        val today = todayLocalIso()
        recomputeDay(today)

        val settings = getPublicSettings()
        val scroll = scrollSummaryForDate(LocalDate.now())
        val tasks = getTasksForDate(today)
        val rpg = getRpgStatusForDate(today)
        val activeFocus = getActiveFocus()
        val suggestions = getSuggestions()

        var flame = FlameLevel.API_SEDANG
        var streakState = StreakState.ACTIVE
        var streakCount = 0
        var frozenDays = 0
        var evalMascot = MascotState.MASCOT_NORMAL
        readableDatabase.rawQuery(
            "SELECT flame_level, streak_state, streak_count, frozen_days, mascot_state FROM daily_scores WHERE score_date = ?",
            arrayOf(today),
        ).use { c ->
            if (c.moveToFirst()) {
                flame = FlameLevel.fromStrLossy(c.getString(0))
                streakState = StreakState.fromStrLossy(c.getString(1))
                streakCount = c.getInt(2)
                frozenDays = c.getInt(3)
                evalMascot = MascotState.fromStrLossy(c.getString(4))
            }
        }

        val ratio = if (settings.dailyScrollLimit > 0) {
            scroll.total.toDouble() / settings.dailyScrollLimit.toDouble()
        } else 1.0
        val alertLevel = when {
            activeFocus != null || ratio >= 1.0 -> "blocked"
            ratio >= 0.80 -> "warn_80"
            else -> "none"
        }

        val hasActivity = scroll.total > 0 || tasks.any { it.isCompleted } || rpg.dailyExpEarned > 0
        val eval = DayEvaluation(flame, streakState, streakCount, frozenDays, evalMascot)
        val liveMascot = StreakEngine.resolveLiveMascot(
            eval = eval,
            focusActive = activeFocus != null,
            scrollRatio = ratio,
            justCompletedTask = justCompletedTask,
            hasAnyActivityToday = hasActivity,
        )

        return DashboardPayload(
            todayDate = today,
            mascotState = liveMascot,
            mascotMicrocopy = StreakEngine.microcopy(
                state = liveMascot,
                streakCount = streakCount,
                scrollExceeded = scroll.total > settings.dailyScrollLimit,
            ),
            flameLevel = flame,
            streakState = streakState,
            streakCount = streakCount,
            frozenDays = frozenDays,
            alertLevel = alertLevel,
            rpg = rpg,
            scroll = scroll,
            tasks = tasks,
            todayNote = getDayNote(today),
            upcoming = getUpcoming(10),
            activeFocus = activeFocus,
            suggestions = suggestions,
            highlightedSuggestion = suggestions.firstOrNull(),
            history7d = getHistoryDays(7),
            storage = getStorageSummary(),
            settings = settings,
        )
    }

    // ============================================================================
    // GOOGLE DRIVE APP DATA SNAPSHOT EXPORT / APPLY & BACKUP JSON (1:1 WINDOWS)
    // ============================================================================
    @Synchronized
    fun exportDeviceScrollSnapshot(daysBack: Long = 14): DeviceScrollSnapshot {
        val cutoff = ZonedDateTime.now(ZoneOffset.UTC).minusDays(daysBack).format(BUCKET_FMT)
        val buckets = mutableListOf<ScrollBucketRecord>()
        readableDatabase.rawQuery(
            """
            SELECT platform, bucket_hour, scroll_count, duration_sec
            FROM scroll_buckets
            WHERE source_os = 'android' AND bucket_hour >= ?
            ORDER BY bucket_hour ASC
            """.trimIndent(),
            arrayOf(cutoff),
        ).use { c ->
            while (c.moveToNext()) {
                buckets.add(
                    ScrollBucketRecord(
                        platform = c.getString(0),
                        bucketHour = c.getString(1),
                        scrollCount = c.getInt(2),
                        durationSec = c.getInt(3),
                    )
                )
            }
        }
        return DeviceScrollSnapshot(
            schemaVersion = 1,
            deviceId = getSetting("device_id"),
            deviceName = getSetting("device_name", "Android-Phone"),
            osType = "android",
            updatedAt = Instant.now().toString(),
            buckets = buckets,
        )
    }

    @Synchronized
    fun replaceRemoteOsScrollSnapshots(snapshots: List<DeviceScrollSnapshot>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("scroll_buckets", "source_os != 'android'", emptyArray())
            for (snap in snapshots) {
                if (snap.osType.equals("android", ignoreCase = true) && snap.deviceId == getSetting("device_id")) {
                    continue
                }
                val osTag = if (snap.osType.equals("windows", ignoreCase = true)) "windows" else snap.osType.lowercase()
                for (b in snap.buckets) {
                    db.execSQL(
                        """
                        INSERT INTO scroll_buckets (platform, bucket_hour, scroll_count, duration_sec, source_os)
                        VALUES (?, ?, ?, ?, ?)
                        ON CONFLICT(platform, bucket_hour, source_os) DO UPDATE SET
                            scroll_count = scroll_count + excluded.scroll_count,
                            duration_sec = duration_sec + excluded.duration_sec
                        """.trimIndent(),
                        arrayOf<Any>(b.platform, b.bucketHour, b.scrollCount, b.durationSec, osTag),
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        recomputeDay(todayLocalIso())
    }

    @Synchronized
    fun exportSharedStateSnapshot(): SharedStateSnapshot {
        val db = readableDatabase
        val tasks = mutableListOf<SyncTaskRecord>()
        db.rawQuery(
            """
            SELECT id, title, notes, scheduled_date, difficulty, exp_reward,
                   is_priority, is_completed, completed_at, created_at, updated_at, deleted_at
            FROM tasks
            """.trimIndent(),
            emptyArray(),
        ).use { c ->
            while (c.moveToNext()) {
                tasks.add(
                    SyncTaskRecord(
                        id = c.getString(0),
                        title = c.getString(1),
                        notes = if (c.isNull(2)) null else c.getString(2),
                        scheduledDate = c.getString(3),
                        difficulty = c.getString(4),
                        expReward = c.getInt(5),
                        isPriority = c.getInt(6) == 1,
                        isCompleted = c.getInt(7) == 1,
                        completedAt = if (c.isNull(8)) null else c.getString(8),
                        createdAt = c.getString(9),
                        updatedAt = c.getString(10),
                        deletedAt = if (c.isNull(11)) null else c.getString(11),
                    )
                )
            }
        }

        val notes = mutableListOf<SyncNoteRecord>()
        db.rawQuery("SELECT note_date, content, updated_at FROM daily_notes", emptyArray()).use { c ->
            while (c.moveToNext()) {
                notes.add(SyncNoteRecord(c.getString(0), c.getString(1), c.getString(2)))
            }
        }

        val suggestions = getSuggestions().map {
            SyncSuggestionRecord(it.id, it.title, it.category, it.expReward, it.timesChosen)
        }

        val xp = mutableListOf<SyncXpRecord>()
        db.rawQuery(
            "SELECT id, source_type, source_id, title, exp_amount, earned_date, created_at FROM xp_ledger",
            emptyArray(),
        ).use { c ->
            while (c.moveToNext()) {
                xp.add(
                    SyncXpRecord(
                        id = c.getString(0),
                        sourceType = c.getString(1),
                        sourceId = c.getString(2),
                        title = c.getString(3),
                        expAmount = c.getInt(4),
                        earnedDate = c.getString(5),
                        createdAt = c.getString(6),
                    )
                )
            }
        }

        return SharedStateSnapshot(
            schemaVersion = 1,
            updatedAt = Instant.now().toString(),
            dailyScrollLimit = getSetting("daily_scroll_limit", "40").toIntOrNull() ?: 40,
            dailyExpTarget = getSetting("daily_exp_target", "100").toIntOrNull() ?: DEFAULT_DAILY_EXP_TARGET,
            settingsUpdatedAt = getSetting("settings_updated_at"),
            tasks = tasks,
            dailyNotes = notes,
            activitySuggestions = suggestions,
            xpLedger = xp,
        )
    }

    @Synchronized
    fun applyMergedSharedState(merged: SharedStateSnapshot) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            setSetting("daily_scroll_limit", merged.dailyScrollLimit.toString())
            setSetting("daily_exp_target", merged.dailyExpTarget.toString())
            setSetting("settings_updated_at", merged.settingsUpdatedAt)

            for (t in merged.tasks) {
                val cv = ContentValues().apply {
                    put("id", t.id)
                    put("title", t.title)
                    if (t.notes != null) put("notes", t.notes) else putNull("notes")
                    put("scheduled_date", t.scheduledDate)
                    put("difficulty", t.difficulty)
                    put("exp_reward", t.expReward)
                    put("is_priority", if (t.isPriority) 1 else 0)
                    put("is_completed", if (t.isCompleted) 1 else 0)
                    if (t.completedAt != null) put("completed_at", t.completedAt) else putNull("completed_at")
                    put("created_at", t.createdAt)
                    put("updated_at", t.updatedAt)
                    if (t.deletedAt != null) put("deleted_at", t.deletedAt) else putNull("deleted_at")
                }
                db.insertWithOnConflict("tasks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            for (n in merged.dailyNotes) {
                val cv = ContentValues().apply {
                    put("note_date", n.noteDate)
                    put("content", n.content)
                    put("updated_at", n.updatedAt)
                }
                db.insertWithOnConflict("daily_notes", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.delete("activity_suggestions", null, null)
            for (s in merged.activitySuggestions) {
                val cv = ContentValues().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("category", s.category)
                    put("exp_reward", s.expReward)
                    put("times_chosen", s.timesChosen)
                }
                db.insertWithOnConflict("activity_suggestions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.delete("xp_ledger", null, null)
            for (x in merged.xpLedger) {
                val cv = ContentValues().apply {
                    put("id", x.id)
                    put("source_type", x.sourceType)
                    put("source_id", x.sourceId)
                    put("title", x.title)
                    put("exp_amount", x.expAmount)
                    put("earned_date", x.earnedDate)
                    put("created_at", x.createdAt)
                }
                db.insertWithOnConflict("xp_ledger", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        recomputeDay(todayLocalIso())
    }

    @Synchronized
    fun exportLocalBackupJson(): String =
        StayProJson.encodeToString(exportSharedStateSnapshot())

    @Synchronized
    fun importLocalBackupJson(rawJson: String): String {
        val incoming = StayProJson.decodeFromString<SharedStateSnapshot>(rawJson)
        val merged = CloudSyncMerger.mergeSharedState(exportSharedStateSnapshot(), incoming)
        applyMergedSharedState(merged)
        return "Cadangan JSON dipulihkan (${merged.tasks.count { it.deletedAt == null }} quest, ${merged.dailyNotes.size} catatan)"
    }
}
