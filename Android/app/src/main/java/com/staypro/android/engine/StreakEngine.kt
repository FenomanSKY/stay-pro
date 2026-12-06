// [Diubah oleh Gemini - 2026-12-06] Mesin deterministik Skor 3 Level Api & Streak Freeze/Thaw 3 Hari (1:1 identik dengan Windows streak.rs)
package com.staypro.android.engine

import kotlin.math.ceil

const val DEFAULT_MAX_FROZEN_DAYS: Int = 3
const val DEFAULT_BERAPI_TASK_RATIO: Double = 0.80

enum class FlameLevel(val id: String, val label: String) {
    BERAPI_API("berapi_api", "Berapi-api"),
    API_SEDANG("api_sedang", "Api sedang"),
    ABU_GOSONG("abu_gosong", "Abu gosong");

    companion object {
        fun fromStrLossy(raw: String?): FlameLevel = when (raw) {
            "berapi_api" -> BERAPI_API
            "api_sedang" -> API_SEDANG
            else -> ABU_GOSONG
        }
    }
}

enum class StreakState(val id: String) {
    ACTIVE("active"),
    FROZEN("frozen"),
    THAWED("thawed"),
    RESET("reset");

    companion object {
        fun fromStrLossy(raw: String?): StreakState = when (raw) {
            "active" -> ACTIVE
            "frozen" -> FROZEN
            "thawed" -> THAWED
            else -> RESET
        }
    }
}

enum class MascotState(val id: String, val svgAssetName: String) {
    MASCOT_NORMAL("mascot_normal", "sora-normal.svg"),
    MASCOT_BERAPI("mascot_berapi", "sora-berapi-api.svg"),
    MASCOT_API_SEDANG("mascot_api_sedang", "sora-api-sedang.svg"),
    MASCOT_SELESAI("mascot_selesai", "sora-selesai.svg"),
    MASCOT_FOCUS("mascot_focus", "sora-focus.svg"),
    MASCOT_FROZEN_1("mascot_frozen_1", "sora-frozen-1.svg"),
    MASCOT_FROZEN_2("mascot_frozen_2", "sora-frozen-2.svg"),
    MASCOT_FROZEN_3("mascot_frozen_3", "sora-frozen-3.svg"),
    MASCOT_ABU_GOSONG("mascot_abu_gosong", "sora-abu-gosong.svg"),
    MASCOT_BOSAN("mascot_bosan", "sora-bosan.svg");

    companion object {
        fun fromStrLossy(raw: String?): MascotState =
            entries.firstOrNull { it.id == raw } ?: MASCOT_NORMAL
    }
}

data class DayMetrics(
    val totalScroll: Int,
    val dailyScrollLimit: Int,
    val tasksTotal: Int,
    val tasksCompleted: Int,
    val focusSessionsCompleted: Int,
    val dailyExpEarned: Int = 0,
    val dailyExpTarget: Int = 0,
)

data class StreakSnapshot(
    val streakCount: Int,
    val frozenDays: Int,
)

data class DayEvaluation(
    val flameLevel: FlameLevel,
    val streakState: StreakState,
    val streakCount: Int,
    val frozenDays: Int,
    val mascotState: MascotState,
)

object StreakEngine {
    fun evaluateFlame(
        metrics: DayMetrics,
        berapiRatio: Double = DEFAULT_BERAPI_TASK_RATIO,
    ): FlameLevel {
        val scrollOk = metrics.totalScroll <= metrics.dailyScrollLimit
        val anyTaskDone = metrics.tasksCompleted >= 1
        val expTargetMet = metrics.dailyExpTarget > 0 && metrics.dailyExpEarned >= metrics.dailyExpTarget
        val taskTargetMet = if (metrics.tasksTotal > 0) {
            val required = ceil(metrics.tasksTotal.toDouble() * berapiRatio).toInt().coerceAtLeast(1)
            metrics.tasksCompleted >= required || (anyTaskDone && expTargetMet)
        } else {
            metrics.focusSessionsCompleted >= 1 || expTargetMet
        }

        return when {
            scrollOk && taskTargetMet -> FlameLevel.BERAPI_API
            scrollOk || anyTaskDone || metrics.dailyExpEarned > 0 -> FlameLevel.API_SEDANG
            else -> FlameLevel.ABU_GOSONG
        }
    }

    private fun frozenMascot(days: Int): MascotState = when (days) {
        0, 1 -> MascotState.MASCOT_FROZEN_1
        2 -> MascotState.MASCOT_FROZEN_2
        else -> MascotState.MASCOT_FROZEN_3
    }

    fun transitionStreak(
        prev: StreakSnapshot,
        flame: FlameLevel,
        maxFrozenDays: Int = DEFAULT_MAX_FROZEN_DAYS,
    ): DayEvaluation {
        val cap = maxFrozenDays.coerceAtLeast(1)

        if (prev.frozenDays == 0) {
            return when (flame) {
                FlameLevel.BERAPI_API -> DayEvaluation(
                    flameLevel = flame,
                    streakState = StreakState.ACTIVE,
                    streakCount = prev.streakCount + 1,
                    frozenDays = 0,
                    mascotState = MascotState.MASCOT_BERAPI,
                )
                FlameLevel.API_SEDANG -> DayEvaluation(
                    flameLevel = flame,
                    streakState = StreakState.ACTIVE,
                    streakCount = prev.streakCount + 1,
                    frozenDays = 0,
                    mascotState = MascotState.MASCOT_API_SEDANG,
                )
                FlameLevel.ABU_GOSONG -> if (prev.streakCount > 0) {
                    DayEvaluation(
                        flameLevel = flame,
                        streakState = StreakState.FROZEN,
                        streakCount = prev.streakCount,
                        frozenDays = 1,
                        mascotState = MascotState.MASCOT_FROZEN_1,
                    )
                } else {
                    DayEvaluation(
                        flameLevel = flame,
                        streakState = StreakState.RESET,
                        streakCount = 0,
                        frozenDays = 0,
                        mascotState = MascotState.MASCOT_ABU_GOSONG,
                    )
                }
            }
        }

        if (flame == FlameLevel.BERAPI_API) {
            return DayEvaluation(
                flameLevel = flame,
                streakState = StreakState.THAWED,
                streakCount = prev.streakCount + 1,
                frozenDays = 0,
                mascotState = MascotState.MASCOT_BERAPI,
            )
        }

        val nextFrozen = prev.frozenDays + 1
        return if (nextFrozen <= cap) {
            DayEvaluation(
                flameLevel = flame,
                streakState = StreakState.FROZEN,
                streakCount = prev.streakCount,
                frozenDays = nextFrozen,
                mascotState = frozenMascot(nextFrozen),
            )
        } else {
            DayEvaluation(
                flameLevel = flame,
                streakState = StreakState.RESET,
                streakCount = 0,
                frozenDays = 0,
                mascotState = MascotState.MASCOT_ABU_GOSONG,
            )
        }
    }

    fun resolveLiveMascot(
        eval: DayEvaluation,
        focusActive: Boolean,
        scrollRatio: Double,
        justCompletedTask: Boolean,
        hasAnyActivityToday: Boolean,
    ): MascotState {
        if (focusActive) return MascotState.MASCOT_FOCUS
        if (justCompletedTask) return MascotState.MASCOT_SELESAI
        if (eval.frozenDays > 0) return frozenMascot(eval.frozenDays)
        if (!hasAnyActivityToday && eval.flameLevel != FlameLevel.ABU_GOSONG) {
            return MascotState.MASCOT_NORMAL
        }
        if (scrollRatio >= 0.80 && scrollRatio < 1.0 && eval.flameLevel != FlameLevel.BERAPI_API) {
            return MascotState.MASCOT_BOSAN
        }
        return eval.mascotState
    }

    // [Diubah oleh Gemini - 2026-12-06] Bedakan microcopy Api sedang saat batas scroll terjaga vs terlewati agar konsisten dengan status kartu scroll
    fun microcopy(
        state: MascotState,
        streakCount: Int,
        scrollExceeded: Boolean = false,
    ): String = when (state) {
        MascotState.MASCOT_NORMAL -> "Belum ada scroll tercatat hari ini. Mulai dengan satu quest utama."
        MascotState.MASCOT_BERAPI -> "Hari produktif penuh. Streak hari ke-$streakCount menyala stabil."
        MascotState.MASCOT_API_SEDANG -> if (scrollExceeded) {
            "Quest hari ini tuntas, tapi batas scroll terlewati. Jaga kuota scroll besok untuk Berapi-api."
        } else {
            "Batas scroll terjaga. Tuntaskan quest hari ini untuk status Berapi-api."
        }
        MascotState.MASCOT_SELESAI -> "Quest selesai. EXP harian dan progres level Sora terus naik."
        MascotState.MASCOT_FOCUS -> "Mode Fokus aktif. Sora menahan TikTok, Shorts, dan Reels sampai sesi selesai."
        MascotState.MASCOT_FROZEN_1 -> "Hari beku 1/3. Raih Berapi-api untuk mencairkan streak ke-$streakCount."
        MascotState.MASCOT_FROZEN_2 -> "Hari beku 2/3. Sisa 1 hari sebelum batas beku streak ke-$streakCount."
        MascotState.MASCOT_FROZEN_3 -> "Hari beku terakhir (3/3). Raih Berapi-api hari ini agar streak tidak mulai dari 0."
        MascotState.MASCOT_ABU_GOSONG -> "Batas scroll terlampaui tanpa quest selesai. Mulai ulang percikan hari ini."
        MascotState.MASCOT_BOSAN -> "Sudah melewati 80% batas scroll harian. Alihkan ke aktivitas pengganti untuk bonus XP."
    }
}
