// [Diubah oleh Gemini - 2026-12-08] Detektor aplikasi + website browser dengan MONITORED_PACKAGES ketat & watchdog overlay saat packageNames dibatasi, ekstraktor video stabil, & anti bolak-balik per hari
package com.staypro.android.engine

import java.time.LocalDate

enum class ScrollPlatform(val id: String, val label: String) {
    TIKTOK("tiktok", "TikTok"),
    YT_SHORTS("yt_shorts", "YT Shorts"),
    IG_REELS("ig_reels", "IG Reels");
}

enum class ScrollCheckResult {
    INITIAL_SEEN,
    COUNTED,
    DUPLICATE_VIDEO,
    COOLDOWN,
    EMPTY_KEY,
}

object TargetAppClassifier {
    val TIKTOK_PACKAGES = setOf(
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.ss.android.ugc.aweme",
    )
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val INSTAGRAM_PACKAGE = "com.instagram.android"

    val BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.brave.browser",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "com.sec.android.app.sbrowser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.kiwibrowser.browser",
    )

    /**
     * Daftar ketat paket yang dipantau AccessibilityService (harus selaras 1:1 dengan android:packageNames di XML).
     * Tidak pernah mencakup aplikasi perbankan, perpesanan, SMS, atau pengelola kata sandi.
     */
    val MONITORED_PACKAGES: Set<String> =
        TIKTOK_PACKAGES + setOf(YOUTUBE_PACKAGE, INSTAGRAM_PACKAGE) + BROWSER_PACKAGES

    fun shouldKeepOverlayVisibleForActiveRoot(
        activeRootPackage: String?,
        ownPackage: String,
    ): Boolean {
        val pkg = activeRootPackage?.trim()?.lowercase().orEmpty()
        if (pkg.isEmpty() || pkg == ownPackage.trim().lowercase()) return false
        return pkg in MONITORED_PACKAGES || isIgnoredSystemPackage(pkg)
    }

    fun isIgnoredSystemPackage(packageName: String): Boolean {
        val pkg = packageName.trim().lowercase()
        return pkg == "com.android.systemui" ||
            pkg.contains("inputmethod") ||
            pkg.contains("keyboard") ||
            pkg == "android"
    }

    /**
     * Membedakan event Accessibility yang dipicu oleh jendela Floating Overlay milik Stay Pro sendiri
     * (`TYPE_ACCESSIBILITY_OVERLAY`, non-focusable) dari pembukaan Activity Stay Pro sungguhan
     * (`MainActivity` / `BlockerOverlayActivity`), agar overlay tidak mematikan dirinya sendiri.
     */
    fun isOwnFloatingOverlayEvent(
        eventPackage: String,
        ownPackage: String,
        activeRootPackage: String?,
        eventClassName: String?,
    ): Boolean {
        if (eventPackage != ownPackage) return false
        val cls = eventClassName.orEmpty()
        if (cls.contains("Activity", ignoreCase = true)) return false
        if (activeRootPackage == ownPackage) return false
        return true
    }

    /**
     * Klasifikasi target dengan mempertimbangkan perilaku browser mobile (Chrome/Brave/Edge)
     * yang sering menyembunyikan sementara `url_bar` saat pengguna scroll ke bawah.
     * Begitu `urlHint` terisi situs non-target atau pengguna pindah dari browser, langsung mengembalikan `null`.
     */
    fun resolveWithBrowserStickiness(
        packageName: String,
        uiHints: Collection<String>,
        urlHint: String,
        previousBrowserPackage: String?,
        previousBrowserPlatform: ScrollPlatform?,
    ): ScrollPlatform? {
        val direct = classify(packageName, uiHints)
        if (direct != null) return direct

        val pkg = packageName.trim().lowercase()
        val prevPkg = previousBrowserPackage?.trim()?.lowercase()
        if (pkg in BROWSER_PACKAGES &&
            prevPkg == pkg &&
            previousBrowserPlatform != null &&
            urlHint.isBlank()
        ) {
            return previousBrowserPlatform
        }
        return null
    }

    /**
     * Memastikan elemen benar-benar memiliki luas layar nyata (menolak slide off-screen WebView/RecyclerView
     * yang di Chrome Android sering tetap `isVisibleToUser=true` tetapi `bounds` menyusut height=0).
     */
    fun isRectActuallyVisible(left: Int, top: Int, right: Int, bottom: Int): Boolean {
        return (right - left) > 2 && (bottom - top) > 2
    }

    /**
     * Memilih URL terbaik untuk penentuan video aktif di browser:
     * 1. Prioritaskan teks langsung dari `url_bar` browser bila sudah mengandung video ID.
     * 2. Jika `url_bar` menunjuk domain target singkat (mis. `m.tiktok.com` tanpa path video),
     *    pakai video ID dari konten halaman yang benar-benar tampil di layar.
     * 3. Jika `url_bar` menunjuk situs non-target (mis. `google.com`), kembalikan `url_bar` apa adanya
     *    agar sisa teks konten lama tidak menahan overlay tetap hidup.
     */
    fun selectBestUrlHint(
        urlBarTexts: Collection<String>,
        contentUrlHints: Collection<String>,
    ): String {
        val cleanBars = urlBarTexts.map { it.trim() }.filter { it.isNotEmpty() }
        val cleanContents = contentUrlHints.map { it.trim() }.filter { it.isNotEmpty() }
        fun hasVideoId(s: String): Boolean {
            val l = s.lowercase()
            return l.contains("/video/") || l.contains("/v/") || l.contains("/shorts/") || l.contains("/reel")
        }

        cleanBars.firstOrNull { hasVideoId(it) }?.let { return it }

        val firstBar = cleanBars.firstOrNull()
        if (firstBar != null) {
            val barIsTarget = classifyBrowserUrlHints(firstBar.lowercase()) != null
            if (barIsTarget) {
                cleanContents.firstOrNull { hasVideoId(it) }?.let { return it }
            }
            return firstBar
        }

        return cleanContents.firstOrNull { hasVideoId(it) } ?: cleanContents.firstOrNull().orEmpty()
    }

    /**
     * Mengklasifikasikan apakah layar aplikasi atau browser saat ini adalah feed video pendek target:
     * - TikTok (aplikasi native maupun website tiktok.com / m.tiktok.com di browser Android)
     * - YouTube Shorts (aplikasi native player Shorts maupun youtube.com/shorts di browser)
     * - Instagram Reels (aplikasi native Reels maupun instagram.com/reels di browser)
     */
    fun classify(packageName: String, uiHints: Collection<String>): ScrollPlatform? {
        val pkg = packageName.trim().lowercase()
        if (pkg in TIKTOK_PACKAGES) return ScrollPlatform.TIKTOK

        val joined = uiHints.joinToString(" ") { it.lowercase() }

        if (pkg in BROWSER_PACKAGES) {
            return classifyBrowserUrlHints(joined)
        }

        if (pkg == YOUTUBE_PACKAGE) {
            val isShorts = joined.contains("reel_recycler") ||
                joined.contains("reel_watch") ||
                joined.contains("shorts_player") ||
                joined.contains("reel_player") ||
                joined.contains("shorts_video") ||
                joined.contains("pivot_bar_shorts")
            return if (isShorts) ScrollPlatform.YT_SHORTS else null
        }

        if (pkg == INSTAGRAM_PACKAGE) {
            val isReels = joined.contains("clips_viewer") ||
                joined.contains("clips_video") ||
                joined.contains("clips_tab") ||
                joined.contains("reels_viewer") ||
                joined.contains("reel_viewer")
            return if (isReels) ScrollPlatform.IG_REELS else null
        }

        return null
    }

    private fun classifyBrowserUrlHints(joinedLower: String): ScrollPlatform? {
        if (joinedLower.contains("tiktok.com")) {
            val isNonFeed = joinedLower.contains("tiktok.com/login") ||
                joinedLower.contains("tiktok.com/upload") ||
                joinedLower.contains("tiktok.com/settings")
            return if (isNonFeed) null else ScrollPlatform.TIKTOK
        }
        if (joinedLower.contains("youtube.com/shorts")) {
            return ScrollPlatform.YT_SHORTS
        }
        if (joinedLower.contains("instagram.com/reels") || joinedLower.contains("instagram.com/reel/")) {
            return ScrollPlatform.IG_REELS
        }
        return null
    }
}

/**
 * Mengekstrak kunci identitas video yang stabil (menyaring jam, counter like/komentar, dan label UI generik)
 * agar ketika pengguna scroll bolak-balik ke video sebelumnya, identitasnya tetap sama persis.
 */
object VideoSignatureExtractor {
    private val TIKTOK_VIDEO_ID_RE = Regex("/(?:video|v)/(\\d{5,})", RegexOption.IGNORE_CASE)
    private val YT_SHORTS_ID_RE = Regex("/shorts/([A-Za-z0-9_-]{6,})", RegexOption.IGNORE_CASE)
    private val IG_REEL_ID_RE = Regex("/reels?/([A-Za-z0-9_-]{5,})", RegexOption.IGNORE_CASE)
    private val CLOCK_RE = Regex("^\\d{1,2}:\\d{2}(?::\\d{2})?$")
    private val STAT_NUM_RE = Regex("^[\\d.,]+\\s*[kKmMbB%]?$")

    private val GENERIC_UI_WORDS = setOf(
        "home", "beranda", "friends", "teman", "inbox", "kotak masuk", "profile", "profil",
        "for you", "untuk anda", "following", "mengikuti", "live", "shop", "toko",
        "search", "cari", "like", "suka", "comment", "komentar", "share", "bagikan",
        "follow", "ikuti", "subscribe", "shorts", "reels", "tiktok", "stay pro",
        "original sound", "suara asli", "mute", "unmute", "pause", "play",
    )

    fun buildStableKey(
        platform: ScrollPlatform,
        urlOrHint: String,
        visibleTexts: Collection<String>,
    ): String {
        val rawUrl = urlOrHint.trim()
        if (rawUrl.isNotEmpty()) {
            when (platform) {
                ScrollPlatform.TIKTOK -> {
                    TIKTOK_VIDEO_ID_RE.find(rawUrl)?.groupValues?.getOrNull(1)?.let { return "tt:$it" }
                }
                ScrollPlatform.YT_SHORTS -> {
                    YT_SHORTS_ID_RE.find(rawUrl)?.groupValues?.getOrNull(1)?.let { return "yt:$it" }
                }
                ScrollPlatform.IG_REELS -> {
                    IG_REEL_ID_RE.find(rawUrl)?.groupValues?.getOrNull(1)?.let { return "ig:$it" }
                }
            }
        }

        // Fallback berbasis teks stabil di layar (handle @kreator + caption/deskripsi video)
        val handles = mutableListOf<String>()
        val snippets = mutableListOf<String>()
        for (raw in visibleTexts) {
            val clean = raw.replace(Regex("\\s+"), " ").trim()
            if (clean.length < 3) continue
            if (CLOCK_RE.matches(clean) || STAT_NUM_RE.matches(clean)) continue
            val lower = clean.lowercase()
            if (lower in GENERIC_UI_WORDS) continue
            if (lower.startsWith("stay pro") || lower.contains("video sama") || lower.contains("sesi +")) continue
            if (lower.startsWith("http://") || lower.startsWith("https://") || lower.contains("tiktok.com")) continue

            if (clean.startsWith("@") && clean.length in 3..40) {
                if (lower !in handles) handles.add(lower)
            } else if (clean.any { it.isLetter() }) {
                val norm = lower.take(48)
                if (norm !in snippets) snippets.add(norm)
            }
        }

        val handlePart = handles.firstOrNull().orEmpty()
        val descPart = snippets
            .sortedByDescending { it.length }
            .take(2)
            .joinToString("|")
        val combined = listOf(handlePart, descPart).filter { it.isNotEmpty() }.joinToString("|")
        return if (combined.isNotEmpty()) "${platform.id}:sig:$combined" else ""
    }
}

/**
 * Pelacak scroll per video unik (anti double-count & anti bolak-balik):
 * - Video pertama saat masuk feed -> INITIAL_SEEN (dicatat tanpa menambah hitungan).
 * - Video baru unik setelah cooldown 650 ms -> COUNTED (+1).
 * - Video yang sudah pernah dilihat/discroll pada hari yang sama -> DUPLICATE_VIDEO (+0).
 * - Daftar video unik otomatis di-reset saat pergantian tanggal.
 */
class ScrollDebouncer(
    private val cooldownMs: Long = 650L,
    private val maxSeenPerDay: Int = 500,
) {
    private var lastCountAtMs: Long = 0L
    private var lastPlatform: ScrollPlatform? = null
    private var activeDateIso: String = ""
    private val seenVideos = LinkedHashSet<String>()

    fun evaluate(
        platform: ScrollPlatform,
        contentKey: String,
        nowMs: Long,
        dateIso: String = LocalDate.now().toString(),
    ): ScrollCheckResult {
        val normalizedKey = contentKey.trim()
        if (normalizedKey.isEmpty()) return ScrollCheckResult.EMPTY_KEY

        if (dateIso != activeDateIso) {
            activeDateIso = dateIso
            seenVideos.clear()
            lastCountAtMs = 0L
            lastPlatform = null
        }

        val compositeKey = "${platform.id}|$normalizedKey"
        if (compositeKey in seenVideos) {
            lastPlatform = platform
            return ScrollCheckResult.DUPLICATE_VIDEO
        }

        val platformPrefix = "${platform.id}|"
        val isFirstForPlatform = seenVideos.none { it.startsWith(platformPrefix) }
        if (isFirstForPlatform) {
            remember(compositeKey)
            lastPlatform = platform
            lastCountAtMs = nowMs
            return ScrollCheckResult.INITIAL_SEEN
        }

        if (platform == lastPlatform && lastCountAtMs > 0L && (nowMs - lastCountAtMs) < cooldownMs) {
            return ScrollCheckResult.COOLDOWN
        }

        remember(compositeKey)
        lastPlatform = platform
        lastCountAtMs = nowMs
        return ScrollCheckResult.COUNTED
    }

    /**
     * Helper kompatibilitas unit test dasar (mengembalikan true untuk video unik baru,
     * menolak video duplikat/bolak-balik dan spam < cooldownMs).
     */
    fun shouldCount(
        platform: ScrollPlatform,
        contentKey: String,
        nowMs: Long,
        dateIso: String = LocalDate.now().toString(),
    ): Boolean {
        val res = evaluate(platform, contentKey, nowMs, dateIso)
        return res == ScrollCheckResult.INITIAL_SEEN || res == ScrollCheckResult.COUNTED
    }

    fun seenCount(): Int = seenVideos.size

    fun reset() {
        lastCountAtMs = 0L
        lastPlatform = null
        activeDateIso = ""
        seenVideos.clear()
    }

    private fun remember(key: String) {
        if (seenVideos.size >= maxSeenPerDay) {
            val it = seenVideos.iterator()
            if (it.hasNext()) {
                it.next()
                it.remove()
            }
        }
        seenVideos.add(key)
    }
}
