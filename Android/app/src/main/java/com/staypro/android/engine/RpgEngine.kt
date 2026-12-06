// [Diubah oleh Gemini - 2026-12-06] Mesin MMORPG Quest, EXP, Level, & Daily Target (1:1 identik dengan Windows rpg.rs)
package com.staypro.android.engine

const val DEFAULT_DAILY_EXP_TARGET: Int = 100
const val DEFAULT_ACTIVITY_EXP: Int = 15
const val FOCUS_EXP_PER_MINUTE: Int = 2

enum class TaskDifficulty(
    val id: String,
    val rankCode: String,
    val label: String,
    val defaultExp: Int,
) {
    RINGAN("ringan", "E", "Ringan", 15),
    SEDANG("sedang", "D", "Sedang", 30),
    BERAT("berat", "C", "Berat", 60),
    EPIK("epik", "B", "Epik", 100),
    BOSS("boss", "S", "Boss", 150);

    companion object {
        fun fromStrLossy(raw: String): TaskDifficulty = when (raw.trim().lowercase()) {
            "ringan", "e", "easy" -> RINGAN
            "berat", "c", "hard" -> BERAT
            "epik", "epic", "b" -> EPIK
            "boss", "s" -> BOSS
            else -> SEDANG
        }
    }
}

data class RpgProfileStatus(
    val level: Int,
    val title: String,
    val rankBadge: String,
    val totalExp: Int,
    val levelExpCurrent: Int,
    val levelExpNeeded: Int,
    val dailyExpEarned: Int,
    val dailyTaskExp: Int,
    val dailyActivityExp: Int,
    val dailyFocusExp: Int,
    val dailyExpTarget: Int,
    val dailyClear: Boolean,
    val dailyRank: String,
)

data class XpActionResult(
    val isCompleted: Boolean,
    val expDelta: Int,
    val leveledUp: Boolean,
    val newLevel: Int,
    val newTitle: String,
    val newRank: String,
)

object RpgEngine {
    /** EXP dibutuhkan untuk naik dari `level` ke `level + 1`: Lv 1 -> 100, Lv 2 -> 150, dst. */
    fun expNeededForLevel(level: Int): Int {
        val lv = level.coerceAtLeast(1)
        return 100 + (lv - 1) * 50
    }

    fun titleAndRankForLevel(level: Int): Pair<String, String> = when (level) {
        in 0..2 -> "Novice" to "E"
        in 3..5 -> "Apprentice" to "D"
        in 6..9 -> "Ranger" to "C"
        in 10..14 -> "Vanguard" to "B"
        in 15..21 -> "Paladin" to "A"
        in 22..29 -> "Grandmaster" to "S"
        else -> "Mythic Sovereign" to "SS"
    }

    fun computeLevelProgress(totalExp: Int): Triple<Int, Int, Int> {
        var level = 1
        var remaining = totalExp.coerceAtLeast(0)
        while (true) {
            val needed = expNeededForLevel(level)
            if (remaining < needed) {
                return Triple(level, remaining, needed)
            }
            remaining -= needed
            level += 1
        }
    }

    fun dailyRankLabel(earned: Int, target: Int): String {
        val cap = target.coerceAtLeast(1)
        val pct = (earned.toDouble() / cap.toDouble()) * 100.0
        return when {
            pct >= 100.0 -> "S · Daily Clear"
            pct >= 70.0 -> "A · Hampir Tuntas"
            pct >= 35.0 -> "C · Terjaga"
            else -> "E · Pemanasan"
        }
    }

    fun buildRpgStatus(
        totalExp: Int,
        dailyTaskExp: Int,
        dailyActivityExp: Int,
        dailyFocusExp: Int,
        dailyExpTarget: Int,
    ): RpgProfileStatus {
        val target = dailyExpTarget.coerceIn(10, 10_000)
        val dailyEarned = (dailyTaskExp + dailyActivityExp + dailyFocusExp).coerceAtLeast(0)
        val (level, cur, needed) = computeLevelProgress(totalExp)
        val (title, rankBadge) = titleAndRankForLevel(level)
        return RpgProfileStatus(
            level = level,
            title = title,
            rankBadge = rankBadge,
            totalExp = totalExp.coerceAtLeast(0),
            levelExpCurrent = cur,
            levelExpNeeded = needed,
            dailyExpEarned = dailyEarned,
            dailyTaskExp = dailyTaskExp.coerceAtLeast(0),
            dailyActivityExp = dailyActivityExp.coerceAtLeast(0),
            dailyFocusExp = dailyFocusExp.coerceAtLeast(0),
            dailyExpTarget = target,
            dailyClear = dailyEarned >= target,
            dailyRank = dailyRankLabel(dailyEarned, target),
        )
    }

    fun clampExpReward(raw: Int?, fallback: Int): Int =
        (raw ?: fallback).coerceIn(5, 1000)

    fun focusExpReward(targetMinutes: Int): Int =
        (targetMinutes.coerceIn(1, 240) * FOCUS_EXP_PER_MINUTE).coerceIn(5, 300)
}
