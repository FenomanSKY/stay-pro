// [Diubah oleh Gemini - 2026-12-08] Jembatan sensor flavor Standard (UsageStatsManager resmi Android, TANPA BIND_ACCESSIBILITY_SERVICE agar bebas blokir Play Protect)
package com.staypro.android.service

import android.app.AppOpsManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.staypro.android.MainActivity
import com.staypro.android.R
import com.staypro.android.data.StayProDatabase
import com.staypro.android.engine.UsageStatsEstimator
import java.time.LocalDate
import java.time.ZoneId

object PlatformSensorBridge {
    private const val CHANNEL_ID = "staypro_scroll_alerts"
    private const val WARN_NOTIF_ID = 4783

    const val EDITION_BADGE = "Edisi Standard"
    const val IS_STANDARD_EDITION = true
    const val SENSOR_CARD_TITLE = "Pemantau Durasi (Usage Access)"
    const val SENSOR_CARD_DESC =
        "Edisi Standard tanpa izin Aksesibilitas (lolos instal langsung dari browser HP). Memantau durasi TikTok, YouTube, & Instagram lewat Usage Access resmi Android lalu mengonversinya menjadi estimasi scroll harian."
    const val ONBOARDING_SENSOR_DESC =
        "Aktifkan izin Usage Access resmi Android agar durasi TikTok, YouTube, dan Instagram tersinkron otomatis ke batas harian Anda."
    const val OPEN_SETTINGS_LABEL_ACTIVE = "Usage Access (Aktif)"
    const val OPEN_SETTINGS_LABEL_IDLE = "Aktifkan Usage Access"
    const val ONBOARDING_BTN_LABEL = "Buka Pengaturan Usage Access"

    fun isSensorEnabled(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openSensorSettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    fun onAppForeground() {
        // Edisi Standard tidak memakai Accessibility Overlay
    }

    /**
     * Membaca total durasi foreground TikTok, Instagram, dan YouTube hari ini via UsageStatsManager
     * lalu mencatat delta estimasi scroll ke SQLite tanpa double-count.
     */
    fun syncUsageIfNeeded(context: Context, db: StayProDatabase): Int {
        if (!isSensorEnabled(context)) return 0
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return 0

        val today = LocalDate.now()
        val todayIso = today.toString()
        val startMs = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val endMs = System.currentTimeMillis()
        if (endMs <= startMs) return 0

        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs)
        }.getOrNull().orEmpty()

        val perPkgMs = HashMap<String, Long>()
        for (st in stats) {
            if (st.lastTimeUsed < startMs) continue
            val ms = st.totalTimeInForeground
            if (ms <= 0L) continue
            val prev = perPkgMs[st.packageName] ?: 0L
            if (ms > prev) perPkgMs[st.packageName] = ms
        }

        val platformSecs = UsageStatsEstimator.aggregateForegroundSecondsByPlatform(perPkgMs)
        var totalAddedScrolls = 0
        for ((platform, currentSec) in platformSecs) {
            val settingKey = "usage_synced_${todayIso}_${platform.id}"
            val lastSec = db.getSetting(settingKey).toIntOrNull() ?: 0
            val delta = UsageStatsEstimator.computeDelta(platform, currentSec, lastSec)
            if (delta.deltaScroll > 0 || delta.deltaSec > 0) {
                if (delta.deltaScroll > 0) {
                    db.recordAndroidScroll(platform.id, deltaScroll = delta.deltaScroll, deltaSec = delta.deltaSec)
                    totalAddedScrolls += delta.deltaScroll
                }
                db.setSetting(settingKey, delta.newSyncedSec.toString())
            }
        }

        if (totalAddedScrolls > 0) {
            maybeNotifyQuota(context, db, todayIso)
        }
        return totalAddedScrolls
    }

    private fun maybeNotifyQuota(context: Context, db: StayProDatabase, todayIso: String) {
        val dash = runCatching { db.getDashboard(false) }.getOrNull() ?: return
        if (dash.alertLevel != "warn_80" && dash.alertLevel != "blocked") return
        val warnKey = "usage_notified_${todayIso}_${dash.alertLevel}"
        if (db.getSetting(warnKey) == "1") return
        db.setSetting(warnKey, "1")

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Peringatan Scroll Stay Pro",
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            nm.createNotificationChannel(ch)
        }
        val pi = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val title = if (dash.alertLevel == "blocked") {
            "Batas scroll harian tercapai (${dash.scroll.total}/${dash.settings.dailyScrollLimit})"
        } else {
            "Mendekati batas scroll (${dash.scroll.total}/${dash.settings.dailyScrollLimit})"
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText("Sora siap membantu! Alihkan ke quest atau aktivitas pengganti berhadiah XP.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(WARN_NOTIF_ID, notif) }
    }
}
