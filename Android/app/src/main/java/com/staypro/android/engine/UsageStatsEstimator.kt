// [Diubah oleh Gemini - 2026-12-08] Estimator murni UsageStatsManager (Edisi Standard tanpa AccessibilityService) — konversi durasi foreground kumulatif menjadi delta scroll bebas double-count
package com.staypro.android.engine

data class UsageScrollDelta(
    val deltaScroll: Int,
    val deltaSec: Int,
    val newSyncedSec: Int,
)

object UsageStatsEstimator {
    fun secondsPerScroll(platform: ScrollPlatform): Int = when (platform) {
        ScrollPlatform.TIKTOK -> 15
        ScrollPlatform.IG_REELS -> 25
        ScrollPlatform.YT_SHORTS -> 45
    }

    /**
     * Menghitung selisih estimasi scroll dari total detik foreground hari ini dibanding titik sinkron terakhir.
     * Memakai selisih floor kumulatif (`current / step - last / step`) agar sisa detik antar sinkron tidak hilang
     * dan pemanggilan berulang pada detik yang sama selalu menghasilkan +0 (anti double-count).
     */
    fun computeDelta(
        platform: ScrollPlatform,
        currentForegroundSec: Int,
        lastSyncedSec: Int,
    ): UsageScrollDelta {
        val safeCurrent = currentForegroundSec.coerceAtLeast(0)
        val safeLast = lastSyncedSec.coerceAtLeast(0)
        if (safeCurrent <= safeLast) {
            return UsageScrollDelta(deltaScroll = 0, deltaSec = 0, newSyncedSec = safeLast)
        }
        val step = secondsPerScroll(platform).coerceAtLeast(1)
        val prevEstimated = safeLast / step
        val nextEstimated = safeCurrent / step
        val deltaScroll = (nextEstimated - prevEstimated).coerceAtLeast(0)
        val deltaSec = safeCurrent - safeLast
        return UsageScrollDelta(
            deltaScroll = deltaScroll,
            deltaSec = deltaSec,
            newSyncedSec = safeCurrent,
        )
    }

    /**
     * Mengelompokkan total milidetik foreground per package Android menjadi detik per ScrollPlatform target.
     * Mengabaikan semua aplikasi non-target (WhatsApp, bank, dll.).
     */
    fun aggregateForegroundSecondsByPlatform(
        foregroundMillisByPackage: Map<String, Long>,
    ): Map<ScrollPlatform, Int> {
        val accumMs = mutableMapOf<ScrollPlatform, Long>()
        for ((rawPkg, rawMs) in foregroundMillisByPackage) {
            if (rawMs <= 0L) continue
            val pkg = rawPkg.trim().lowercase()
            val platform = when {
                pkg in TargetAppClassifier.TIKTOK_PACKAGES -> ScrollPlatform.TIKTOK
                pkg == TargetAppClassifier.INSTAGRAM_PACKAGE -> ScrollPlatform.IG_REELS
                pkg == TargetAppClassifier.YOUTUBE_PACKAGE -> ScrollPlatform.YT_SHORTS
                else -> null
            } ?: continue
            accumMs[platform] = (accumMs[platform] ?: 0L) + rawMs
        }
        return accumMs.mapValues { (_, ms) -> (ms / 1000L).toInt().coerceAtLeast(0) }
    }
}
