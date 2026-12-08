// [Diubah oleh Gemini - 2026-12-06] Unit test JVM deterministik Stay Pro Android (RPG, 7 Vektor Streak, Debouncer 650ms, PKCE RFC 7636, & Google Drive Merge 1:1 Windows)
package com.staypro.android

import com.staypro.android.engine.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StayProEngineTest {

    // =========================================================================
    // 1. MMORPG RPG ENGINE (1:1 IDENTIK DENGAN WINDOWS rpg.rs)
    // =========================================================================
    @Test
    fun testRpgTaskDifficultyTiersAndFocusExp() {
        assertEquals(15, TaskDifficulty.fromStrLossy("ringan").defaultExp)
        assertEquals(30, TaskDifficulty.fromStrLossy("sedang").defaultExp)
        assertEquals(60, TaskDifficulty.fromStrLossy("berat").defaultExp)
        assertEquals(100, TaskDifficulty.fromStrLossy("epik").defaultExp)
        assertEquals(150, TaskDifficulty.fromStrLossy("boss").defaultExp)
        assertEquals("sedang", TaskDifficulty.fromStrLossy("unknown").id)
        assertEquals("S", TaskDifficulty.BOSS.rankCode)

        assertEquals(30, RpgEngine.focusExpReward(15))
        assertEquals(50, RpgEngine.focusExpReward(25))
        assertEquals(90, RpgEngine.focusExpReward(45))
        assertEquals(300, RpgEngine.focusExpReward(240))
    }

    @Test
    fun testRpgLevelCurveTitlesAndDailyRank() {
        val s0 = RpgEngine.buildRpgStatus(0, 0, 0, 0, 100)
        assertEquals(1, s0.level)
        assertEquals(0, s0.levelExpCurrent)
        assertEquals(100, s0.levelExpNeeded)
        assertEquals("Novice", s0.title)
        assertFalse(s0.dailyClear)

        val s1 = RpgEngine.buildRpgStatus(100, 100, 0, 0, 100)
        assertEquals(2, s1.level)
        assertEquals(0, s1.levelExpCurrent)
        assertEquals(150, s1.levelExpNeeded)
        assertTrue(s1.dailyClear)
        assertEquals("S · Daily Clear", s1.dailyRank)

        // 100 + 150 + 200 = 450 XP -> Lv 4 (35/250) Apprentice
        val s4 = RpgEngine.buildRpgStatus(485, 60, 25, 0, 100)
        assertEquals(4, s4.level)
        assertEquals(35, s4.levelExpCurrent)
        assertEquals(250, s4.levelExpNeeded)
        assertEquals("Apprentice", s4.title)
        assertEquals("D", s4.rankBadge)
        assertEquals(85, s4.dailyExpEarned)
        assertEquals("A · Hampir Tuntas", s4.dailyRank)
    }

    // =========================================================================
    // 2. STREAK ENGINE — 7 TEST VECTOR RESMI (docs/ARCHITECTURE.md §4.4)
    // =========================================================================
    @Test
    fun testOfficial7StreakVectors() {
        val v1 = StreakEngine.transitionStreak(StreakSnapshot(0, 0), FlameLevel.ABU_GOSONG)
        assertEquals(0, v1.streakCount); assertEquals(0, v1.frozenDays); assertEquals(StreakState.RESET, v1.streakState)

        val v2 = StreakEngine.transitionStreak(StreakSnapshot(5, 0), FlameLevel.API_SEDANG)
        assertEquals(6, v2.streakCount); assertEquals(0, v2.frozenDays); assertEquals(StreakState.ACTIVE, v2.streakState)

        val v3 = StreakEngine.transitionStreak(StreakSnapshot(6, 0), FlameLevel.ABU_GOSONG)
        assertEquals(6, v3.streakCount); assertEquals(1, v3.frozenDays); assertEquals(StreakState.FROZEN, v3.streakState)
        assertEquals(MascotState.MASCOT_FROZEN_1, v3.mascotState)

        val v4 = StreakEngine.transitionStreak(StreakSnapshot(6, 1), FlameLevel.BERAPI_API)
        assertEquals(7, v4.streakCount); assertEquals(0, v4.frozenDays); assertEquals(StreakState.THAWED, v4.streakState)

        val v5 = StreakEngine.transitionStreak(StreakSnapshot(6, 2), FlameLevel.API_SEDANG)
        assertEquals(6, v5.streakCount); assertEquals(3, v5.frozenDays); assertEquals(StreakState.FROZEN, v5.streakState)
        assertEquals(MascotState.MASCOT_FROZEN_3, v5.mascotState)

        val v6 = StreakEngine.transitionStreak(StreakSnapshot(6, 3), FlameLevel.BERAPI_API)
        assertEquals(7, v6.streakCount); assertEquals(0, v6.frozenDays); assertEquals(StreakState.THAWED, v6.streakState)

        val v7 = StreakEngine.transitionStreak(StreakSnapshot(6, 3), FlameLevel.ABU_GOSONG)
        assertEquals(0, v7.streakCount); assertEquals(0, v7.frozenDays); assertEquals(StreakState.RESET, v7.streakState)
        assertEquals(MascotState.MASCOT_ABU_GOSONG, v7.mascotState)
    }

    @Test
    fun testEvaluateFlameAndLiveMascotPriority() {
        assertEquals(
            FlameLevel.BERAPI_API,
            StreakEngine.evaluateFlame(DayMetrics(12, 40, 3, 1, 0, dailyExpEarned = 150, dailyExpTarget = 100)),
        )
        assertEquals(
            FlameLevel.ABU_GOSONG,
            StreakEngine.evaluateFlame(DayMetrics(41, 40, 2, 0, 0, dailyExpEarned = 0, dailyExpTarget = 100)),
        )

        val eval = StreakEngine.transitionStreak(StreakSnapshot(3, 0), FlameLevel.API_SEDANG)
        assertEquals(MascotState.MASCOT_FOCUS, StreakEngine.resolveLiveMascot(eval, true, 0.2, false, true))
        assertEquals(MascotState.MASCOT_SELESAI, StreakEngine.resolveLiveMascot(eval, false, 0.2, true, true))
        assertEquals(MascotState.MASCOT_BOSAN, StreakEngine.resolveLiveMascot(eval, false, 0.85, false, true))
        assertEquals(MascotState.MASCOT_NORMAL, StreakEngine.resolveLiveMascot(eval, false, 0.0, false, false))
    }

    // =========================================================================
    // 3. SCROLL CLASSIFIER & DEBOUNCER 650 MS
    // =========================================================================
    @Test
    fun testPlatformClassifierAndScrollDebouncer() {
        assertEquals(ScrollPlatform.TIKTOK, TargetAppClassifier.classify("com.zhiliaoapp.musically", emptyList()))
        assertEquals(ScrollPlatform.YT_SHORTS, TargetAppClassifier.classify("com.google.android.youtube", listOf("reel_player_page_container")))
        assertNull(TargetAppClassifier.classify("com.google.android.youtube", listOf("watch_player_normal")))
        assertEquals(ScrollPlatform.IG_REELS, TargetAppClassifier.classify("com.instagram.android", listOf("clips_viewer_view_pager")))
        assertNull(TargetAppClassifier.classify("com.instagram.android", listOf("feed_timeline")))

        val debouncer = ScrollDebouncer(cooldownMs = 650L)
        assertTrue(debouncer.shouldCount(ScrollPlatform.TIKTOK, "vid-1", 1000L))
        assertFalse(debouncer.shouldCount(ScrollPlatform.TIKTOK, "vid-1", 2000L)) // konten sama ditolak
        assertFalse(debouncer.shouldCount(ScrollPlatform.TIKTOK, "vid-2", 1400L)) // < 650ms ditolak
        assertTrue(debouncer.shouldCount(ScrollPlatform.TIKTOK, "vid-2", 1700L))  // >= 650ms + konten baru diterima
    }

    @Test
    fun testBrowserTikTokDetectionAndAntiBackAndForthPerVideo() {
        // Deteksi website TikTok/Shorts/Reels di browser Android (Chrome, Brave, Edge)
        assertEquals(
            ScrollPlatform.TIKTOK,
            TargetAppClassifier.classify("com.android.chrome", listOf("url_bar", "https://www.tiktok.com/@kreator/video/7412345")),
        )
        assertEquals(
            ScrollPlatform.TIKTOK,
            TargetAppClassifier.classify("com.brave.browser", listOf("m.tiktok.com/foryou")),
        )
        assertEquals(
            ScrollPlatform.YT_SHORTS,
            TargetAppClassifier.classify("com.android.chrome", listOf("m.youtube.com/shorts/abc999")),
        )
        assertEquals(
            ScrollPlatform.IG_REELS,
            TargetAppClassifier.classify("com.microsoft.emmx", listOf("instagram.com/reels/xyz123")),
        )
        assertNull(TargetAppClassifier.classify("com.android.chrome", listOf("https://www.tiktok.com/login")))
        assertNull(TargetAppClassifier.classify("com.android.chrome", listOf("https://www.google.com/search?q=staypro")))

        // Anti bolak-balik: A (awal) -> B (+1) -> C (+1) -> balik B (+0) -> balik A (+0) -> balik C (+0) -> D (+1)
        val tracker = ScrollDebouncer(cooldownMs = 650L)
        assertEquals(
            ScrollCheckResult.INITIAL_SEEN,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7001", 1000L, "2026-12-06"),
        )
        assertEquals(
            ScrollCheckResult.COUNTED,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7002", 2000L, "2026-12-06"),
        )
        assertEquals(
            ScrollCheckResult.COOLDOWN,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7003", 2300L, "2026-12-06"),
        )
        assertEquals(
            ScrollCheckResult.COUNTED,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7003", 2900L, "2026-12-06"),
        )
        // Scroll bolak-balik ke video yang sudah ditonton -> DUPLICATE_VIDEO (tidak dihitung)
        assertEquals(
            ScrollCheckResult.DUPLICATE_VIDEO,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7002", 4000L, "2026-12-06"),
        )
        assertEquals(
            ScrollCheckResult.DUPLICATE_VIDEO,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7001", 5000L, "2026-12-06"),
        )
        assertEquals(
            ScrollCheckResult.DUPLICATE_VIDEO,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7003", 6000L, "2026-12-06"),
        )
        // Video baru -> COUNTED (+1)
        assertEquals(
            ScrollCheckResult.COUNTED,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7004", 7000L, "2026-12-06"),
        )
        assertEquals(4, tracker.seenCount())

        // Pergantian hari -> daftar video unik reset
        assertEquals(
            ScrollCheckResult.INITIAL_SEEN,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7001", 8000L, "2026-12-07"),
        )
        assertEquals(
            ScrollCheckResult.COUNTED,
            tracker.evaluate(ScrollPlatform.TIKTOK, "tt:7002", 9000L, "2026-12-07"),
        )

        // Signature video stabil menyaring angka like/jam sehingga video yang sama identik saat discroll balik
        val key1 = VideoSignatureExtractor.buildStableKey(
            platform = ScrollPlatform.TIKTOK,
            urlOrHint = "https://www.tiktok.com/@siti/video/74123456789?foo=1",
            visibleTexts = listOf("12:01", "24.5K", "@siti", "Resep kopi susu gula aren"),
        )
        val key2 = VideoSignatureExtractor.buildStableKey(
            platform = ScrollPlatform.TIKTOK,
            urlOrHint = "https://www.tiktok.com/@siti/video/74123456789?foo=2",
            visibleTexts = listOf("12:04", "24.6K", "@siti", "Resep kopi susu gula aren"),
        )
        assertEquals(key1, key2)
        assertTrue(key1.contains("74123456789"))

        // Tanpa URL video ID (mis. aplikasi TikTok native) -> pakai author + caption stabil, abaikan counter 12.4K / 11:30
        val appKey1 = VideoSignatureExtractor.buildStableKey(
            platform = ScrollPlatform.TIKTOK,
            urlOrHint = "",
            visibleTexts = listOf("11:30", "12.4K", "340", "@budigaming", "Tutorial build PC hemat 5 juta #fyp"),
        )
        val appKey2 = VideoSignatureExtractor.buildStableKey(
            platform = ScrollPlatform.TIKTOK,
            urlOrHint = "",
            visibleTexts = listOf("11:32", "12.5K", "342", "@budigaming", "Tutorial build PC hemat 5 juta #fyp"),
        )
        assertEquals(appKey1, appKey2)
        assertTrue(appKey1.isNotBlank())
    }

    // =========================================================================
    // 4. GOOGLE DRIVE PKCE RFC 7636 & CONFLICT-FREE MERGE (1:1 WINDOWS gdrive.rs)
    // =========================================================================
    @Test
    fun testPkceRfc7636OfficialVectorAndClientJsonParser() {
        // RFC 7636 Appendix B official test vector
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, PkceHelper.pkceCodeChallenge(verifier))

        val sampleJson = """{"installed":{"client_id":"12345.apps.googleusercontent.com","client_secret":"GOCSPX-demo"}}"""
        val (cid, csec) = CloudSyncMerger.parseGoogleClientJson(sampleJson)
        assertEquals("12345.apps.googleusercontent.com", cid)
        assertEquals("GOCSPX-demo", csec)
    }

    @Test
    fun testMergeSharedStateConflictFreeSoftDeleteAndAntiExploitXp() {
        val local = SharedStateSnapshot(
            updatedAt = "2026-12-06T10:00:00Z",
            dailyScrollLimit = 40,
            dailyExpTarget = 100,
            settingsUpdatedAt = "2026-12-06T08:00:00Z",
            tasks = listOf(
                SyncTaskRecord(
                    id = "t-1", title = "Quest Android", scheduledDate = "2026-12-06",
                    difficulty = "boss", expReward = 150, isPriority = true, isCompleted = true,
                    createdAt = "2026-12-06T07:00:00Z", updatedAt = "2026-12-06T09:00:00Z",
                ),
            ),
            dailyNotes = listOf(SyncNoteRecord("2026-12-06", "Catatan lama", "2026-12-06T08:00:00Z")),
            activitySuggestions = listOf(SyncSuggestionRecord("s-and", "Push-up 5 menit", "fisik", 15, 2)),
            xpLedger = listOf(
                SyncXpRecord("xp-t-1", "task", "t-1", "Quest Android", 150, "2026-12-06", "2026-12-06T09:00:00Z"),
            ),
        )

        val remote = SharedStateSnapshot(
            updatedAt = "2026-12-06T11:00:00Z",
            dailyScrollLimit = 25,
            dailyExpTarget = 150,
            settingsUpdatedAt = "2026-12-06T10:30:00Z",
            tasks = listOf(
                // Windows membatalkan centang t-1 lebih baru -> XP t-1 harus ikut dicabut (anti-exploit)
                SyncTaskRecord(
                    id = "t-1", title = "Quest Android", scheduledDate = "2026-12-06",
                    difficulty = "boss", expReward = 150, isPriority = true, isCompleted = false,
                    createdAt = "2026-12-06T07:00:00Z", updatedAt = "2026-12-06T10:45:00Z",
                ),
                SyncTaskRecord(
                    id = "t-win", title = "Quest Windows", scheduledDate = "2026-12-06",
                    difficulty = "berat", expReward = 60, isPriority = false, isCompleted = true,
                    createdAt = "2026-12-06T09:30:00Z", updatedAt = "2026-12-06T10:00:00Z",
                ),
            ),
            dailyNotes = listOf(SyncNoteRecord("2026-12-06", "Catatan terbaru dari Windows", "2026-12-06T10:30:00Z")),
            activitySuggestions = listOf(SyncSuggestionRecord("s-win", "push-up 5 menit", "Fisik", 20, 4)),
            xpLedger = listOf(
                SyncXpRecord("xp-t-win", "task", "t-win", "Quest Windows", 60, "2026-12-06", "2026-12-06T10:00:00Z"),
            ),
        )

        val merged = CloudSyncMerger.mergeSharedState(local, remote)
        assertEquals(25, merged.dailyScrollLimit)
        assertEquals(150, merged.dailyExpTarget)
        assertEquals(2, merged.tasks.size)
        assertFalse(merged.tasks.first { it.id == "t-1" }.isCompleted)
        assertEquals("Catatan terbaru dari Windows", merged.dailyNotes.first().content)
        // Dedupe aktivitas lintas OS + ambil max timesChosen & expReward
        assertEquals(1, merged.activitySuggestions.size)
        assertEquals(4, merged.activitySuggestions.first().timesChosen)
        assertEquals(20, merged.activitySuggestions.first().expReward)
        // Anti-exploit: xp-t-1 terbuang, hanya xp-t-win yang tersisa!
        assertEquals(1, merged.xpLedger.size)
        assertEquals("xp-t-win", merged.xpLedger.first().id)

        // Pastikan roundtrip JSON kompatibel dengan field snake_case Rust
        val encoded = StayProJson.encodeToString(merged)
        assertTrue(encoded.contains("\"daily_scroll_limit\":25"))
        assertTrue(encoded.contains("\"daily_exp_target\":150"))
        assertTrue(encoded.contains("\"xp_ledger\""))
    }

    @Test
    fun testSumWindowsScrollToday() {
        val snapWin = DeviceScrollSnapshot(
            deviceId = "win-1",
            deviceName = "Windows-Desktop",
            osType = "windows",
            updatedAt = "2026-12-06T10:00:00Z",
            buckets = listOf(
                ScrollBucketRecord("yt_shorts", "2026-12-06T03:00:00Z", 12, 90),
                ScrollBucketRecord("tiktok", "2026-12-06T05:00:00Z", 8, 60),
                ScrollBucketRecord("tiktok", "2026-12-05T05:00:00Z", 99, 600), // kemarin, tidak masuk!
            ),
        )
        val total = CloudSyncMerger.sumOtherOsScrollForDate(
            snapshots = listOf(snapWin),
            targetOsType = "windows",
            localDate = LocalDate.of(2026, 12, 6),
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(20, total)
    }

    // =========================================================================
    // 5. REGRESI LIVE QA: MICROCOPY API SEDANG, BATCH KALENDER, & ASYNC COLD START
    // =========================================================================
    @Test
    fun testApiSedangMicrocopyDistinguishesScrollExceededVsScrollSafe() {
        val whenSafe = StreakEngine.microcopy(
            state = MascotState.MASCOT_API_SEDANG,
            streakCount = 2,
            scrollExceeded = false,
        )
        assertTrue(
            "Saat scroll aman, microcopy harus menyatakan batas scroll terjaga: $whenSafe",
            whenSafe.contains("Batas scroll terjaga", ignoreCase = true),
        )

        val whenExceeded = StreakEngine.microcopy(
            state = MascotState.MASCOT_API_SEDANG,
            streakCount = 2,
            scrollExceeded = true,
        )
        assertFalse(
            "Saat scroll terlewati, microcopy TIDAK boleh bilang batas scroll terjaga: $whenExceeded",
            whenExceeded.contains("Batas scroll terjaga", ignoreCase = true),
        )
        assertTrue(
            "Saat scroll terlewati, microcopy harus menyebut batas scroll terlewati: $whenExceeded",
            whenExceeded.contains("batas scroll terlewati", ignoreCase = true),
        )
    }

    @Test
    fun testCalendarMonthBuilderBatchGroupsTasksWithoutPerDayQueries() {
        val tasksByDate = mapOf(
            "2026-12-06" to listOf(
                com.staypro.android.data.TaskItem(
                    id = "t1",
                    title = "Boss Quest",
                    scheduledDate = "2026-12-06",
                    difficulty = TaskDifficulty.BOSS,
                    expReward = 150,
                    isPriority = true,
                    isCompleted = true,
                ),
            ),
            "2026-12-07" to listOf(
                com.staypro.android.data.TaskItem(
                    id = "t2",
                    title = "Publish GitHub",
                    scheduledDate = "2026-12-07",
                    difficulty = TaskDifficulty.SEDANG,
                    expReward = 30,
                    isPriority = true,
                    isCompleted = false,
                ),
            ),
        )
        val notesByDate = mapOf("2026-12-07" to "Review sinkronisasi\nBaris kedua")

        val payload = com.staypro.android.data.CalendarMonthAssembler.assemble(
            year = 2026,
            month = 12,
            today = LocalDate.of(2026, 12, 6),
            scoreMap = emptyMap(),
            tasksByDate = tasksByDate,
            noteMap = notesByDate,
            defaultExpTarget = 120,
        )

        assertEquals(31, payload.daysInMonth)
        val day6 = payload.days[5]
        assertTrue(day6.isToday)
        assertEquals(1, day6.tasksTotal)
        assertEquals(1, day6.tasksCompleted)
        assertFalse(day6.hasPriorityTask) // sudah selesai

        val day7 = payload.days[6]
        assertTrue(day7.isFuture)
        assertEquals(1, day7.tasksTotal)
        assertEquals(0, day7.tasksCompleted)
        assertTrue(day7.hasPriorityTask)
        assertEquals("Publish GitHub", day7.firstTaskTitle)
        assertEquals("Review sinkronisasi", day7.notePreview)

        val day8 = payload.days[7]
        assertEquals(0, day8.tasksTotal)
        assertNull(day8.notePreview)
    }

    @Test
    fun testLoadingPlaceholderUiStateIsNonBlockingAndSafe() {
        val today = LocalDate.of(2026, 12, 6)
        val placeholder = com.staypro.android.ui.StayProUiState.loadingPlaceholder(today)
        assertTrue(placeholder.isLoading)
        assertEquals("2026-12-06", placeholder.selectedDate)
        assertEquals(2026, placeholder.calYear)
        assertEquals(12, placeholder.calMonth)
        assertEquals(0, placeholder.dashboard.tasks.size)
    }

    @Test
    fun testSelfOverlayEventFilterAndStickyBrowserPlatform() {
        // 1. Event dari jendela Floating Overlay milik Stay Pro sendiri (saat Chrome/TikTok aktif) WAJIB diabaikan agar overlay tidak bunuh diri
        assertTrue(
            TargetAppClassifier.isOwnFloatingOverlayEvent(
                eventPackage = "com.staypro.android",
                ownPackage = "com.staypro.android",
                activeRootPackage = "com.android.chrome",
                eventClassName = "android.widget.LinearLayout",
            ),
        )
        assertTrue(
            TargetAppClassifier.isOwnFloatingOverlayEvent(
                eventPackage = "com.staypro.android",
                ownPackage = "com.staypro.android",
                activeRootPackage = null,
                eventClassName = "android.widget.TextView",
            ),
        )
        // Namun saat pengguna benar-benar membuka MainActivity Stay Pro -> BUKAN event overlay -> harus sembunyikan HUD
        assertFalse(
            TargetAppClassifier.isOwnFloatingOverlayEvent(
                eventPackage = "com.staypro.android",
                ownPackage = "com.staypro.android",
                activeRootPackage = "com.staypro.android",
                eventClassName = "com.staypro.android.MainActivity",
            ),
        )
        assertFalse(
            TargetAppClassifier.isOwnFloatingOverlayEvent(
                eventPackage = "com.staypro.android",
                ownPackage = "com.staypro.android",
                activeRootPackage = "com.android.chrome",
                eventClassName = "com.staypro.android.service.BlockerOverlayActivity",
            ),
        )

        // 2. Saat url_bar Chrome tersembunyi sementara waktu scroll -> tetap mempertahankan platform TikTok
        assertEquals(
            ScrollPlatform.TIKTOK,
            TargetAppClassifier.resolveWithBrowserStickiness(
                packageName = "com.android.chrome",
                uiHints = listOf("@kreator1", "Resep cepat"),
                urlHint = "",
                previousBrowserPackage = "com.android.chrome",
                previousBrowserPlatform = ScrollPlatform.TIKTOK,
            ),
        )
        // Namun saat pindah ke situs lain di Chrome -> langsung null agar overlay menghilang
        assertNull(
            TargetAppClassifier.resolveWithBrowserStickiness(
                packageName = "com.android.chrome",
                uiHints = listOf("google.com/search?q=cuaca"),
                urlHint = "google.com/search?q=cuaca",
                previousBrowserPackage = "com.android.chrome",
                previousBrowserPlatform = ScrollPlatform.TIKTOK,
            ),
        )
        // Saat keluar dari Chrome ke Launcher -> langsung null
        assertNull(
            TargetAppClassifier.resolveWithBrowserStickiness(
                packageName = "com.google.android.apps.nexuslauncher",
                uiHints = listOf("Workspace"),
                urlHint = "",
                previousBrowserPackage = "com.android.chrome",
                previousBrowserPlatform = ScrollPlatform.TIKTOK,
            ),
        )
    }

    @Test
    fun testBrowserUrlBarPriorityAndZeroHeightOffscreenFilter() {
        // 1. url_bar browser selalu diprioritaskan daripada teks slide lain di WebView
        val chosen = TargetAppClassifier.selectBestUrlHint(
            urlBarTexts = listOf("127.0.0.1:8799/tiktok.com/@masak_kilat/video/7400002"),
            contentUrlHints = listOf("tiktok.com/@teknologi_id/video/7400001"),
        )
        assertEquals("127.0.0.1:8799/tiktok.com/@masak_kilat/video/7400002", chosen)
        assertEquals("tt:7400002", VideoSignatureExtractor.buildStableKey(ScrollPlatform.TIKTOK, chosen, emptyList()))

        // Jika url_bar hanya menampilkan domain singkat tanpa video ID, gunakan video ID dari konten yang benar-benar tampil
        val chosenFallback = TargetAppClassifier.selectBestUrlHint(
            urlBarTexts = listOf("m.tiktok.com"),
            contentUrlHints = listOf("tiktok.com/@coding_santai/video/7400003"),
        )
        assertEquals("tiktok.com/@coding_santai/video/7400003", chosenFallback)

        // Jika url_bar berpindah ke situs non-target (google.com), JANGAN ambil sisa konten tiktok lama
        val chosenNonTarget = TargetAppClassifier.selectBestUrlHint(
            urlBarTexts = listOf("google.com/search?q=staypro"),
            contentUrlHints = listOf("tiktok.com/@teknologi_id/video/7400001"),
        )
        assertEquals("google.com/search?q=staypro", chosenNonTarget)

        // 2. Elemen off-screen di WebView Chrome Android memiliki bounds height == 0 ([189,2339][892,2339]) -> wajib ditolak!
        assertFalse(TargetAppClassifier.isRectActuallyVisible(189, 2339, 892, 2339))
        assertFalse(TargetAppClassifier.isRectActuallyVisible(0, 0, 0, 100))
        assertTrue(TargetAppClassifier.isRectActuallyVisible(178, 963, 903, 1005))
    }

    @Test
    fun testMonitoredPackagesStrictScopeAndOverlayWatchdogHide() {
        // Daftar paket yang dipantau AccessibilityService hanya mencakup TikTok, YouTube, Instagram, & browser
        val monitored = TargetAppClassifier.MONITORED_PACKAGES
        assertTrue("com.zhiliaoapp.musically" in monitored)
        assertTrue("com.google.android.youtube" in monitored)
        assertTrue("com.instagram.android" in monitored)
        assertTrue("com.android.chrome" in monitored)
        // Tidak boleh mencakup aplikasi perbankan, chat, atau launcher
        assertFalse("com.whatsapp" in monitored)
        assertFalse("com.bca" in monitored)
        assertFalse("com.google.android.apps.nexuslauncher" in monitored)

        // Watchdog overlay saat android:packageNames dibatasi:
        // - Tetap tampil jika root aktif adalah TikTok, Chrome, atau SystemUI/keyboard sementara
        assertTrue(TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot("com.zhiliaoapp.musically", "com.staypro.android"))
        assertTrue(TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot("com.android.chrome", "com.staypro.android"))
        assertTrue(TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot("com.android.systemui", "com.staypro.android"))
        // - Wajib sembunyi jika pengguna keluar ke Home, WhatsApp, app bank, Stay Pro sendiri, atau root null
        assertFalse(TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot(null, "com.staypro.android"))
        assertFalse(TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot("com.staypro.android", "com.staypro.android"))
        assertFalse(TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot("com.google.android.apps.nexuslauncher", "com.staypro.android"))
        assertFalse(TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot("com.whatsapp", "com.staypro.android"))
        assertFalse(TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot("id.co.bri.brimo", "com.staypro.android"))
    }

    @Test
    fun testUsageStatsEstimatorComputesExactCumulativeDeltaWithoutDoubleCount() {
        // Edisi Standard (UsageStatsManager): 15 dtk TikTok = 1 estimasi scroll, tanpa kehilangan sisa detik
        val d1 = com.staypro.android.engine.UsageStatsEstimator.computeDelta(
            platform = ScrollPlatform.TIKTOK,
            currentForegroundSec = 8,
            lastSyncedSec = 0,
        )
        assertEquals(0, d1.deltaScroll)
        assertEquals(8, d1.deltaSec)
        assertEquals(8, d1.newSyncedSec)

        // Lanjut nonton 8 detik lagi (total 16 dtk) -> melewati 15 dtk -> +1 scroll!
        val d2 = com.staypro.android.engine.UsageStatsEstimator.computeDelta(
            platform = ScrollPlatform.TIKTOK,
            currentForegroundSec = 16,
            lastSyncedSec = d1.newSyncedSec,
        )
        assertEquals(1, d2.deltaScroll)
        assertEquals(8, d2.deltaSec)
        assertEquals(16, d2.newSyncedSec)

        // Sync ulang pada detik yang sama -> +0 (anti double-count!)
        val d3 = com.staypro.android.engine.UsageStatsEstimator.computeDelta(
            platform = ScrollPlatform.TIKTOK,
            currentForegroundSec = 16,
            lastSyncedSec = d2.newSyncedSec,
        )
        assertEquals(0, d3.deltaScroll)
        assertEquals(0, d3.deltaSec)

        // Agregasi multi-paket (TikTok + Instagram + YouTube, abaikan WhatsApp)
        val totals = com.staypro.android.engine.UsageStatsEstimator.aggregateForegroundSecondsByPlatform(
            mapOf(
                "com.zhiliaoapp.musically" to 60_000L,
                "com.ss.android.ugc.trill" to 15_000L,
                "com.instagram.android" to 50_000L,
                "com.google.android.youtube" to 90_000L,
                "com.whatsapp" to 900_000L,
            )
        )
        assertEquals(75, totals[ScrollPlatform.TIKTOK])
        assertEquals(50, totals[ScrollPlatform.IG_REELS])
        assertEquals(90, totals[ScrollPlatform.YT_SHORTS])
        assertEquals(3, totals.size)
    }
}
