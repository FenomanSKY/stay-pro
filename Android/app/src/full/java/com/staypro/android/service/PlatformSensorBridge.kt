// [Diubah oleh Gemini - 2026-12-08] Jembatan sensor flavor Full (AccessibilityService ketat + Floating Live Scroll Counter HUD)
package com.staypro.android.service

import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.staypro.android.data.StayProDatabase

object PlatformSensorBridge {
    const val EDITION_BADGE = "Edisi Full"
    const val IS_STANDARD_EDITION = false
    const val SENSOR_CARD_TITLE = "Sensor Scroll Android"
    const val SENSOR_CARD_DESC =
        "Ruang lingkup ketat: hanya memantau TikTok, YouTube Shorts, Instagram Reels, dan browser (anti bolak-balik per video). Floating HUD aktif otomatis tanpa izin Overlay tambahan."
    const val ONBOARDING_SENSOR_DESC =
        "Aktifkan layanan Aksesibilitas Stay Pro agar TikTok, YT Shorts, dan IG Reels terhitung otomatis per video unik."
    const val OPEN_SETTINGS_LABEL_ACTIVE = "Aksesibilitas (Aktif)"
    const val OPEN_SETTINGS_LABEL_IDLE = "Aktifkan Sensor"
    const val ONBOARDING_BTN_LABEL = "Buka Pengaturan Aksesibilitas"

    fun isSensorEnabled(context: Context): Boolean =
        DoomscrollAccessibilityService.isServiceEnabled(context)

    fun openSensorSettings(context: Context) {
        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun onAppForeground() {
        DoomscrollAccessibilityService.requestHideOverlay()
    }

    fun syncUsageIfNeeded(context: Context, db: StayProDatabase): Int = 0
}
