// [Diubah oleh Gemini - 2026-12-08] AccessibilityService ruang lingkup ketat (android:packageNames) + watchdog auto-hide saat pindah ke Home/app non-target + Floating HUD tanpa SYSTEM_ALERT_WINDOW
package com.staypro.android.service

import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.app.NotificationCompat
import com.staypro.android.MainActivity
import com.staypro.android.R
import com.staypro.android.StayProApp
import com.staypro.android.engine.ScrollCheckResult
import com.staypro.android.engine.ScrollDebouncer
import com.staypro.android.engine.ScrollPlatform
import com.staypro.android.engine.TargetAppClassifier
import com.staypro.android.engine.VideoSignatureExtractor
import java.lang.ref.WeakReference

class DoomscrollAccessibilityService : AccessibilityService() {

    private val debouncer = ScrollDebouncer(cooldownMs = 650L)
    private lateinit var overlayManager: ScrollCounterOverlayManager
    private val watchdogHandler = Handler(Looper.getMainLooper())
    private var lastBlockLaunchAtMs = 0L
    private var warnedDateIso = ""
    private var sessionUniqueScrolls = 0
    private var activeVideoKey = ""
    private var lastBrowserPackage: String? = null
    private var lastBrowserPlatform: ScrollPlatform? = null

    private val overlayWatchdog = object : Runnable {
        override fun run() {
            if (!::overlayManager.isInitialized || !overlayManager.isShowing) return
            val activePkg = runCatching { rootInActiveWindow?.packageName?.toString() }.getOrNull()
            if (!TargetAppClassifier.shouldKeepOverlayVisibleForActiveRoot(activePkg, packageName)) {
                hideOverlayAndResetBrowser()
                return
            }
            watchdogHandler.postDelayed(this, 900L)
        }
    }

    companion object {
        private const val CHANNEL_ID = "staypro_scroll_alerts"
        private const val WARN_NOTIF_ID = 4782
        @Volatile
        private var activeInstance: WeakReference<DoomscrollAccessibilityService>? = null

        fun requestHideOverlay() {
            activeInstance?.get()?.hideOverlayAndResetBrowser()
        }

        fun isServiceEnabled(context: Context): Boolean {
            val expected = ComponentName(context, DoomscrollAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            while (splitter.hasNext()) {
                val cn = ComponentName.unflattenFromString(splitter.next())
                if (cn == expected) return true
            }
            return false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlayManager = ScrollCounterOverlayManager(this)
        activeInstance = WeakReference(this)
        ensureNotificationChannel()
    }

    override fun onDestroy() {
        watchdogHandler.removeCallbacks(overlayWatchdog)
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        if (::overlayManager.isInitialized) {
            overlayManager.destroy()
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString() ?: return
        if (TargetAppClassifier.isIgnoredSystemPackage(pkg)) return

        val app = application as? StayProApp ?: return

        // Abaikan event Accessibility dari jendela Floating Overlay milik Stay Pro sendiri agar HUD tidak mematikan dirinya sendiri
        if (pkg == packageName) {
            val activeRootPkg = rootInActiveWindow?.packageName?.toString()
            if (TargetAppClassifier.isOwnFloatingOverlayEvent(
                    eventPackage = pkg,
                    ownPackage = packageName,
                    activeRootPackage = activeRootPkg,
                    eventClassName = event.className?.toString(),
                )
            ) {
                return
            }
            lastBrowserPackage = null
            lastBrowserPlatform = null
            hideOverlaySafe()
            return
        }

        val scan = collectScreenSnapshot(event, pkg)
        val platform = TargetAppClassifier.resolveWithBrowserStickiness(
            packageName = pkg,
            uiHints = scan.hints,
            urlHint = scan.urlHint,
            previousBrowserPackage = lastBrowserPackage,
            previousBrowserPlatform = lastBrowserPlatform,
        )
        if (platform == null) {
            // Sembunyikan overlay segera saat keluar dari TikTok/Shorts/Reels (termasuk ganti tab/situs browser)
            val isBrowser = pkg.trim().lowercase() in TargetAppClassifier.BROWSER_PACKAGES
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                !isBrowser ||
                scan.urlHint.isNotBlank()
            ) {
                lastBrowserPackage = null
                lastBrowserPlatform = null
                hideOverlaySafe()
            }
            return
        }

        if (pkg.trim().lowercase() in TargetAppClassifier.BROWSER_PACKAGES) {
            lastBrowserPackage = pkg
            lastBrowserPlatform = platform
        } else {
            lastBrowserPackage = null
            lastBrowserPlatform = null
        }

        val db = app.database
        val dash = db.getDashboard(false)

        // Jika Focus Mode aktif atau kuota harian sudah habis -> sembunyikan HUD counter & langsung blokir!
        if (dash.activeFocus != null || dash.alertLevel == "blocked") {
            hideOverlaySafe()
            triggerBlockOverlay(platform, dash.activeFocus != null)
            return
        }

        // Bangun identitas video stabil untuk mencegah double-count saat bolak-balik scroll
        val stableKey = VideoSignatureExtractor.buildStableKey(
            platform = platform,
            urlOrHint = scan.urlHint,
            visibleTexts = scan.visibleTexts,
        ).ifBlank {
            buildFallbackContentKey(event, scan.hints)
        }

        val nowMs = System.currentTimeMillis()
        if (stableKey.isNotBlank() &&
            (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
                event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
                event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
        ) {
            when (debouncer.evaluate(platform, stableKey, nowMs, dash.todayDate)) {
                ScrollCheckResult.INITIAL_SEEN -> {
                    activeVideoKey = stableKey
                    showOverlaySafe(
                        platform = platform,
                        total = dash.scroll.total,
                        limit = dash.settings.dailyScrollLimit,
                        duplicateNotice = false,
                        clearDuplicateNotice = true,
                    )
                }

                ScrollCheckResult.COUNTED -> {
                    activeVideoKey = stableKey
                    sessionUniqueScrolls += 1
                    db.recordAndroidScroll(platform.id, deltaScroll = 1, deltaSec = 9)
                    app.notifyStateChanged()

                    val updated = db.getDashboard(false)
                    if (updated.alertLevel == "blocked") {
                        hideOverlaySafe()
                        triggerBlockOverlay(platform, updated.activeFocus != null)
                    } else {
                        showOverlaySafe(
                            platform = platform,
                            total = updated.scroll.total,
                            limit = updated.settings.dailyScrollLimit,
                            duplicateNotice = false,
                            clearDuplicateNotice = true,
                        )
                        if (updated.alertLevel == "warn_80" && warnedDateIso != updated.todayDate) {
                            warnedDateIso = updated.todayDate
                            showSoftWarningNotification(updated.scroll.total, updated.settings.dailyScrollLimit)
                        }
                    }
                }

                ScrollCheckResult.DUPLICATE_VIDEO -> {
                    // Scroll bolak-balik ke video yang sudah pernah dilihat -> TIDAK dihitung (+0)!
                    val switchedBackToOldVideo = stableKey != activeVideoKey
                    activeVideoKey = stableKey
                    showOverlaySafe(
                        platform = platform,
                        total = dash.scroll.total,
                        limit = dash.settings.dailyScrollLimit,
                        duplicateNotice = switchedBackToOldVideo,
                    )
                }

                ScrollCheckResult.COOLDOWN,
                ScrollCheckResult.EMPTY_KEY -> {
                    showOverlaySafe(
                        platform = platform,
                        total = dash.scroll.total,
                        limit = dash.settings.dailyScrollLimit,
                        duplicateNotice = false,
                    )
                }
            }
        } else {
            showOverlaySafe(
                platform = platform,
                total = dash.scroll.total,
                limit = dash.settings.dailyScrollLimit,
                duplicateNotice = false,
            )
        }
    }

    override fun onInterrupt() {
        hideOverlaySafe()
    }

    private fun showOverlaySafe(
        platform: ScrollPlatform,
        total: Int,
        limit: Int,
        duplicateNotice: Boolean,
        clearDuplicateNotice: Boolean = false,
    ) {
        if (!::overlayManager.isInitialized) return
        overlayManager.showOrUpdate(
            platform = platform,
            totalScroll = total,
            dailyLimit = limit,
            sessionUnique = sessionUniqueScrolls,
            seenToday = debouncer.seenCount(),
            duplicateNotice = duplicateNotice,
            clearDuplicateNotice = clearDuplicateNotice,
        )
        watchdogHandler.removeCallbacks(overlayWatchdog)
        watchdogHandler.postDelayed(overlayWatchdog, 900L)
    }

    private fun hideOverlayAndResetBrowser() {
        lastBrowserPackage = null
        lastBrowserPlatform = null
        hideOverlaySafe()
    }

    private fun hideOverlaySafe() {
        watchdogHandler.removeCallbacks(overlayWatchdog)
        if (::overlayManager.isInitialized) {
            overlayManager.hide()
        }
    }

    private data class ScreenSnapshot(
        val hints: List<String>,
        val visibleTexts: List<String>,
        val urlHint: String,
    )

    private fun collectBrowserUrlBarTexts(root: AccessibilityNodeInfo, pkg: String): List<String> {
        val result = ArrayList<String>(4)
        val viewIds = listOf(
            "$pkg:id/url_bar",
            "$pkg:id/location_bar",
            "$pkg:id/mozac_browser_toolbar_url_view",
            "$pkg:id/search_box_text",
        )
        for (vid in viewIds) {
            val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(vid) }.getOrNull() ?: continue
            for (n in nodes) {
                val txt = n.text?.toString()?.trim().orEmpty()
                if (txt.isNotEmpty() && txt !in result) {
                    result.add(txt.take(180))
                }
            }
        }
        return result
    }

    private fun collectScreenSnapshot(event: AccessibilityEvent, pkg: String): ScreenSnapshot {
        val hints = ArrayList<String>(32)
        val visibleTexts = ArrayList<String>(32)
        val urlBarTexts = ArrayList<String>(4)
        val contentUrlHints = ArrayList<String>(8)

        event.className?.toString()?.let { hints.add(it) }
        event.contentDescription?.toString()?.let {
            hints.add(it)
            visibleTexts.add(it)
        }
        event.source?.viewIdResourceName?.let { hints.add(it) }

        val root = rootInActiveWindow ?: return ScreenSnapshot(hints, visibleTexts, "")

        // O(1) lookup address bar browser SEBELUM DFS WebView agar tidak pernah terpotong kuota node
        if (pkg.trim().lowercase() in TargetAppClassifier.BROWSER_PACKAGES) {
            val directBars = collectBrowserUrlBarTexts(root, pkg)
            for (b in directBars) {
                urlBarTexts.add(b)
                hints.add(b)
            }
        }

        collectNodes(
            node = root,
            hints = hints,
            visibleTexts = visibleTexts,
            urlBarTexts = urlBarTexts,
            contentUrlHints = contentUrlHints,
            depth = 0,
            scratchRect = Rect(),
        )

        val bestUrl = TargetAppClassifier.selectBestUrlHint(urlBarTexts, contentUrlHints)
        return ScreenSnapshot(hints, visibleTexts, bestUrl)
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        hints: MutableList<String>,
        visibleTexts: MutableList<String>,
        urlBarTexts: MutableList<String>,
        contentUrlHints: MutableList<String>,
        depth: Int,
        scratchRect: Rect,
    ) {
        if (depth > 16 || (hints.size >= 80 && visibleTexts.size >= 48 && contentUrlHints.size >= 4)) {
            return
        }
        val resId = node.viewIdResourceName.orEmpty()
        if (resId.isNotEmpty() && hints.size < 80) {
            hints.add(resId)
        }
        val textStr = node.text?.toString()?.trim().orEmpty()
        val descStr = node.contentDescription?.toString()?.trim().orEmpty()

        val isUrlNode = resId.contains("url_bar", ignoreCase = true) ||
            resId.contains("location_bar", ignoreCase = true) ||
            resId.contains("search_box_text", ignoreCase = true) ||
            resId.contains("mozac_browser_toolbar_url_view", ignoreCase = true)

        node.getBoundsInScreen(scratchRect)
        val isOnScreen = node.isVisibleToUser &&
            TargetAppClassifier.isRectActuallyVisible(
                scratchRect.left,
                scratchRect.top,
                scratchRect.right,
                scratchRect.bottom,
            )

        if (textStr.isNotEmpty() && (isUrlNode || isOnScreen)) {
            val lower = textStr.lowercase()
            if (isUrlNode) {
                val clipped = textStr.take(180)
                if (clipped !in urlBarTexts) urlBarTexts.add(clipped)
                if (hints.size < 80) hints.add(clipped)
            } else if (lower.contains("tiktok.com") || lower.contains("youtube.com/shorts") || lower.contains("instagram.com/reel")) {
                val clipped = textStr.take(180)
                if (clipped !in contentUrlHints) contentUrlHints.add(clipped)
                if (hints.size < 80) hints.add(clipped)
            }
            if (isOnScreen && !isUrlNode && visibleTexts.size < 48) {
                visibleTexts.add(textStr.take(80))
            }
        }
        if (descStr.isNotEmpty() && isOnScreen) {
            if (hints.size < 80) hints.add(descStr.take(64))
            if (visibleTexts.size < 48) visibleTexts.add(descStr.take(80))
        }

        val childCap = node.childCount.coerceAtMost(18)
        for (i in 0 until childCap) {
            val child = node.getChild(i) ?: continue
            collectNodes(child, hints, visibleTexts, urlBarTexts, contentUrlHints, depth + 1, scratchRect)
        }
    }

    private fun buildFallbackContentKey(event: AccessibilityEvent, hints: List<String>): String {
        val idxPart = if (event.fromIndex >= 0) "${event.fromIndex}:${event.toIndex}" else ""
        val desc = event.contentDescription?.toString()?.take(40).orEmpty()
        val hintSample = hints.firstOrNull { it.contains("title") || it.contains("author") || it.contains("desc") }.orEmpty()
        val combined = "$idxPart|$desc|$hintSample".trim('|')
        return if (combined.isBlank() || combined == "||") "" else combined
    }

    private fun triggerBlockOverlay(platform: ScrollPlatform, isFocusMode: Boolean) {
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastBlockLaunchAtMs < 2000L) return
        lastBlockLaunchAtMs = nowMs

        performGlobalAction(GLOBAL_ACTION_BACK)

        val intent = Intent(this, BlockerOverlayActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(BlockerOverlayActivity.EXTRA_PLATFORM, platform.label)
            putExtra(BlockerOverlayActivity.EXTRA_IS_FOCUS, isFocusMode)
        }
        startActivity(intent)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Peringatan Kuota Scroll Stay Pro",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Mengingatkan dengan lembut saat kuota scroll harian mencapai 80%."
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun showSoftWarningNotification(totalScroll: Int, limit: Int) {
        ensureNotificationChannel()
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Sora mengingatkan: 80% batas scroll terpakai")
            .setContentText("$totalScroll / $limit scroll hari ini (Android + Windows). Yuk alihkan ke aktivitas berhadiah XP!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(WARN_NOTIF_ID, notif)
    }
}
