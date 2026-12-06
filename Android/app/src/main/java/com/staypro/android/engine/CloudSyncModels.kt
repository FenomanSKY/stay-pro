// [Diubah oleh Gemini - 2026-12-06] Kontrak JSON Google Drive appDataFolder, PKCE S256, & Merge Deterministik (1:1 identik dengan Windows gdrive.rs)
package com.staypro.android.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Base64

const val SHARED_STATE_FILENAME = "staypro-shared-state.json"
const val DEVICE_FILE_PREFIX = "staypro-device-"

val StayProJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = false
}

@Serializable
data class ScrollBucketRecord(
    val platform: String,
    @SerialName("bucket_hour") val bucketHour: String,
    @SerialName("scroll_count") val scrollCount: Int,
    @SerialName("duration_sec") val durationSec: Int = 0,
)

@Serializable
data class DeviceScrollSnapshot(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    @SerialName("device_id") val deviceId: String,
    @SerialName("device_name") val deviceName: String,
    @SerialName("os_type") val osType: String,
    @SerialName("updated_at") val updatedAt: String,
    val buckets: List<ScrollBucketRecord> = emptyList(),
)

@Serializable
data class SyncTaskRecord(
    val id: String,
    val title: String,
    val notes: String? = null,
    @SerialName("scheduled_date") val scheduledDate: String,
    val difficulty: String = "sedang",
    @SerialName("exp_reward") val expReward: Int = 30,
    @SerialName("is_priority") val isPriority: Boolean = false,
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("deleted_at") val deletedAt: String? = null,
)

@Serializable
data class SyncNoteRecord(
    @SerialName("note_date") val noteDate: String,
    val content: String,
    @SerialName("updated_at") val updatedAt: String,
)

@Serializable
data class SyncSuggestionRecord(
    val id: String,
    val title: String,
    val category: String,
    @SerialName("exp_reward") val expReward: Int = 15,
    @SerialName("times_chosen") val timesChosen: Int = 0,
)

@Serializable
data class SyncXpRecord(
    val id: String,
    @SerialName("source_type") val sourceType: String,
    @SerialName("source_id") val sourceId: String,
    val title: String,
    @SerialName("exp_amount") val expAmount: Int,
    @SerialName("earned_date") val earnedDate: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class SharedStateSnapshot(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    @SerialName("updated_at") val updatedAt: String,
    @SerialName("daily_scroll_limit") val dailyScrollLimit: Int = 40,
    @SerialName("daily_exp_target") val dailyExpTarget: Int = 100,
    @SerialName("settings_updated_at") val settingsUpdatedAt: String = "",
    val tasks: List<SyncTaskRecord> = emptyList(),
    @SerialName("daily_notes") val dailyNotes: List<SyncNoteRecord> = emptyList(),
    @SerialName("activity_suggestions") val activitySuggestions: List<SyncSuggestionRecord> = emptyList(),
    @SerialName("xp_ledger") val xpLedger: List<SyncXpRecord> = emptyList(),
)

@Serializable
data class CloudFileInfo(
    val name: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    @SerialName("modified_time") val modifiedTime: String = "",
)

data class SyncReport(
    val ok: Boolean,
    val pushedBuckets: Int,
    val windowsScrollToday: Int,
    val message: String,
)

object PkceHelper {
    fun sha256(bytes: ByteArray): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(bytes)

    fun base64UrlEncode(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    fun pkceCodeChallenge(verifier: String): String =
        base64UrlEncode(sha256(verifier.toByteArray(Charsets.US_ASCII)))

    fun generateCodeVerifier(): String {
        val buf = ByteArray(48)
        SecureRandom().nextBytes(buf)
        return base64UrlEncode(buf)
    }
}

object CloudSyncMerger {
    /** Membaca berkas `client_secret_*.json` (tipe `installed`, `web`, maupun root datar). */
    fun parseGoogleClientJson(rawJson: String): Pair<String, String> {
        val elem = StayProJson.parseToJsonElement(rawJson)
        val root = elem.jsonObject
        val node: JsonObject = (root["installed"] ?: root["web"] ?: root).jsonObject
        val clientId = node["client_id"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        require(clientId.isNotEmpty()) {
            "Field client_id tidak ditemukan pada berkas JSON Google"
        }
        val clientSecret = node["client_secret"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        return clientId to clientSecret
    }

    /**
     * Merge deterministik bebas bentrok antara Android & Windows (1:1 identik dengan `gdrive.rs::merge_shared_state`).
     */
    fun mergeSharedState(
        local: SharedStateSnapshot,
        remote: SharedStateSnapshot,
        nowIso: String = Instant.now().toString(),
    ): SharedStateSnapshot {
        // 1. Settings: latest settingsUpdatedAt wins
        val useRemoteSettings = remote.settingsUpdatedAt > local.settingsUpdatedAt
        val dailyScrollLimit = if (useRemoteSettings) remote.dailyScrollLimit else local.dailyScrollLimit
        val dailyExpTarget = if (useRemoteSettings) remote.dailyExpTarget else local.dailyExpTarget
        val settingsUpdatedAt = if (useRemoteSettings) remote.settingsUpdatedAt else local.settingsUpdatedAt

        // 2. Tasks: union by id, latest updatedAt wins (supports completion + soft delete)
        val taskMap = LinkedHashMap<String, SyncTaskRecord>()
        for (t in local.tasks) taskMap[t.id] = t
        for (t in remote.tasks) {
            val existing = taskMap[t.id]
            if (existing == null || t.updatedAt > existing.updatedAt) {
                taskMap[t.id] = t
            }
        }
        val mergedTasks = taskMap.values.sortedWith(compareBy<SyncTaskRecord> { it.scheduledDate }.thenBy { it.id })

        // 3. Daily notes: union by noteDate, latest updatedAt wins
        val noteMap = LinkedHashMap<String, SyncNoteRecord>()
        for (n in local.dailyNotes) noteMap[n.noteDate] = n
        for (n in remote.dailyNotes) {
            val existing = noteMap[n.noteDate]
            if (existing == null || n.updatedAt > existing.updatedAt) {
                noteMap[n.noteDate] = n
            }
        }
        val mergedNotes = noteMap.values.sortedBy { it.noteDate }

        // 4. Activity suggestions: dedupe by normalized (title, category) to prevent starter duplication across OS
        val sugMap = LinkedHashMap<String, SyncSuggestionRecord>()
        for (s in local.activitySuggestions + remote.activitySuggestions) {
            val key = "${s.title.trim().lowercase()}|${s.category.trim().lowercase()}"
            val existing = sugMap[key]
            if (existing == null) {
                sugMap[key] = s
            } else {
                sugMap[key] = existing.copy(
                    timesChosen = maxOf(existing.timesChosen, s.timesChosen),
                    expReward = maxOf(existing.expReward, s.expReward),
                )
            }
        }
        val mergedSuggestions = sugMap.values.sortedBy { it.title }

        // 5. XP Ledger: union by id; prune task XP entries whose merged task is unchecked or soft-deleted
        val validCompletedTasks = mergedTasks.associate { it.id to (it.isCompleted && it.deletedAt == null) }
        val xpMap = LinkedHashMap<String, SyncXpRecord>()
        for (x in local.xpLedger + remote.xpLedger) {
            if (x.sourceType == "task") {
                val isValid = validCompletedTasks[x.sourceId]
                if (isValid == false) continue
            }
            xpMap.putIfAbsent(x.id, x)
        }
        val mergedXp = xpMap.values.sortedWith(compareBy<SyncXpRecord> { it.createdAt }.thenBy { it.id })

        return SharedStateSnapshot(
            schemaVersion = 1,
            updatedAt = nowIso,
            dailyScrollLimit = dailyScrollLimit,
            dailyExpTarget = dailyExpTarget,
            settingsUpdatedAt = settingsUpdatedAt,
            tasks = mergedTasks,
            dailyNotes = mergedNotes,
            activitySuggestions = mergedSuggestions,
            xpLedger = mergedXp,
        )
    }

    /** Menghitung total scroll perangkat Windows pada tanggal lokal tertentu dari snapshot perangkat di Drive. */
    fun sumOtherOsScrollForDate(
        snapshots: List<DeviceScrollSnapshot>,
        targetOsType: String,
        localDate: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Int {
        val startUtc = localDate.atStartOfDay(zoneId).withZoneSameInstant(ZoneOffset.UTC)
        val endUtc = startUtc.plusHours(24)
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:00:00'Z'")
        val startStr = startUtc.format(fmt)
        val endStr = endUtc.format(fmt)

        var total = 0
        for (snap in snapshots) {
            if (snap.osType.equals(targetOsType, ignoreCase = true)) {
                for (b in snap.buckets) {
                    if (b.bucketHour >= startStr && b.bucketHour < endStr) {
                        total += b.scrollCount
                    }
                }
            }
        }
        return total
    }
}
