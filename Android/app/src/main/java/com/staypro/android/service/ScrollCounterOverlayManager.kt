// [Diubah oleh Gemini - 2026-12-07] Floating Live Scroll Counter HUD Overlay untuk Android (tampil otomatis di atas aplikasi & website TikTok/Shorts/Reels, anti self-event, clear duplicate notice saat video baru)
package com.staypro.android.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.staypro.android.engine.ScrollPlatform
import kotlin.math.abs

class ScrollCounterOverlayManager(
    private val context: Context,
    private val preferAccessibilityOverlay: Boolean = true,
) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var rootView: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var dotView: View? = null
    private var headerText: TextView? = null
    private var countText: TextView? = null
    private var subText: TextView? = null
    private var toggleBtn: TextView? = null
    private var barFill: View? = null
    private var barTrack: FrameLayout? = null

    private var collapsed = false
    private var lastPlatform: ScrollPlatform = ScrollPlatform.TIKTOK
    private var lastTotal = 0
    private var lastLimit = 40
    private var lastSession = 0
    private var lastSeen = 0
    private var duplicateNoticeUntilMs = 0L

    private val clearDupRunnable = Runnable {
        if (rootView != null) {
            applyVisualState()
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics,
    ).toInt()

    fun showOrUpdate(
        platform: ScrollPlatform,
        totalScroll: Int,
        dailyLimit: Int,
        sessionUnique: Int,
        seenToday: Int,
        duplicateNotice: Boolean = false,
        clearDuplicateNotice: Boolean = false,
    ) {
        mainHandler.post {
            lastPlatform = platform
            lastTotal = totalScroll
            lastLimit = dailyLimit.coerceAtLeast(1)
            lastSession = sessionUnique
            lastSeen = seenToday

            if (duplicateNotice) {
                duplicateNoticeUntilMs = System.currentTimeMillis() + 1850L
                mainHandler.removeCallbacks(clearDupRunnable)
                mainHandler.postDelayed(clearDupRunnable, 1900L)
            } else if (clearDuplicateNotice) {
                duplicateNoticeUntilMs = 0L
                mainHandler.removeCallbacks(clearDupRunnable)
            }

            if (rootView == null) {
                attachOverlayView()
            }
            applyVisualState()
        }
    }

    fun hide() {
        mainHandler.post {
            mainHandler.removeCallbacks(clearDupRunnable)
            detachNow()
        }
    }

    fun destroy() {
        hide()
    }

    private fun resolveOverlayWindowType(): Int {
        if (preferAccessibilityOverlay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1) {
            return WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun attachOverlayView() {
        if (!preferAccessibilityOverlay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
            return
        }

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(10).toFloat()
            clipToOutline = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(9), dp(10), dp(7))
        }

        val dot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply {
                marginEnd = dp(8)
            }
        }
        dotView = dot

        val textCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginEnd = dp(10)
            }
        }

        val hdr = TextView(context).apply {
            setTextColor(Color.parseColor("#A4A8B2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 1
        }
        headerText = hdr

        val cnt = TextView(context).apply {
            setTextColor(Color.parseColor("#F0F0F2"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            typeface = Typeface.create("monospace", Typeface.BOLD)
            maxLines = 1
        }
        countText = cnt

        val sub = TextView(context).apply {
            setTextColor(Color.parseColor("#8C929E"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            maxLines = 1
        }
        subText = sub

        textCol.addView(hdr)
        textCol.addView(cnt)
        textCol.addView(sub)

        val toggle = TextView(context).apply {
            text = "−"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1AFFFFFF"))
                cornerRadius = dp(6).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
            setOnClickListener {
                collapsed = !collapsed
                applyVisualState()
            }
        }
        toggleBtn = toggle

        topRow.addView(dot)
        topRow.addView(textCol)
        topRow.addView(toggle)
        container.addView(topRow)

        val track = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(4),
            ).apply {
                marginStart = dp(12)
                marginEnd = dp(12)
                bottomMargin = dp(8)
            }
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#22FFFFFF"))
                cornerRadius = dp(2).toFloat()
            }
            clipToOutline = true
        }
        val fill = View(context).apply {
            layoutParams = FrameLayout.LayoutParams(0, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        track.addView(fill)
        barTrack = track
        barFill = fill
        container.addView(track)

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            resolveOverlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12)
            y = dp(96)
        }

        // Izinkan pengguna menggeser posisi HUD di layar agar tidak menutupi tombol TikTok
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        container.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = lp.x
                    initY = lp.y
                    touchX = ev.rawX
                    touchY = ev.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (touchX - ev.rawX).toInt()
                    val dy = (ev.rawY - touchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) moved = true
                    if (moved) {
                        lp.x = (initX + dx).coerceAtLeast(dp(4))
                        lp.y = (initY + dy).coerceAtLeast(dp(36))
                        runCatching { wm.updateViewLayout(container, lp) }
                    }
                    true
                }
                else -> moved
            }
        }

        val added = runCatching {
            wm.addView(container, lp)
            true
        }.getOrDefault(false)

        if (added) {
            rootView = container
            params = lp
        }
    }

    private fun applyVisualState() {
        val container = rootView ?: return
        val ratio = lastTotal.toFloat() / lastLimit.coerceAtLeast(1).toFloat()
        val isBlocked = ratio >= 1.0f
        val isWarn = ratio >= 0.80f && !isBlocked
        val isDup = System.currentTimeMillis() < duplicateNoticeUntilMs

        val accentColor = when {
            isBlocked -> Color.parseColor("#E5484D")
            isWarn -> Color.parseColor("#EAB308")
            else -> Color.parseColor("#4CC38A")
        }
        val borderColor = when {
            isBlocked -> Color.parseColor("#88E5484D")
            isWarn || isDup -> Color.parseColor("#88EAB308")
            else -> Color.parseColor("#2EFFFFFF")
        }

        container.background = GradientDrawable().apply {
            setColor(Color.parseColor("#EC16181D"))
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), borderColor)
        }
        dotView?.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(accentColor)
        }

        if (collapsed) {
            headerText?.visibility = View.GONE
            subText?.visibility = View.GONE
            countText?.text = "$lastTotal/$lastLimit"
            countText?.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            toggleBtn?.text = "+"
        } else {
            headerText?.visibility = View.VISIBLE
            subText?.visibility = View.VISIBLE
            headerText?.text = "Stay Pro · ${lastPlatform.label}"
            countText?.text = "$lastTotal / $lastLimit scroll"
            countText?.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            subText?.text = when {
                isDup -> "Video sama · tidak dihitung (+0)"
                isWarn -> "Mendekati batas 80% harian!"
                else -> "Sesi +$lastSession unik · $lastSeen ditonton"
            }
            subText?.setTextColor(
                when {
                    isDup -> Color.parseColor("#EAB308")
                    isWarn -> Color.parseColor("#FDE68A")
                    else -> Color.parseColor("#8C929E")
                }
            )
            toggleBtn?.text = "−"
        }

        barFill?.background = GradientDrawable().apply {
            setColor(accentColor)
            cornerRadius = dp(2).toFloat()
        }
        barTrack?.post {
            val trackW = barTrack?.width ?: 0
            if (trackW > 0) {
                val fillW = (trackW * ratio.coerceIn(0f, 1f)).toInt().coerceAtLeast(if (lastTotal > 0) dp(4) else 0)
                barFill?.layoutParams = FrameLayout.LayoutParams(fillW, FrameLayout.LayoutParams.MATCH_PARENT)
                barFill?.requestLayout()
            }
        }
    }

    private fun detachNow() {
        val v = rootView ?: return
        runCatching { wm.removeView(v) }
        rootView = null
        params = null
        dotView = null
        headerText = null
        countText = null
        subText = null
        toggleBtn = null
        barFill = null
        barTrack = null
    }
}
