// [Diubah oleh Gemini - 2026-12-06] Klien OAuth 2.0 PKCE S256 & Google Drive appDataFolder REST v3 Android (kompatibel 100% dengan Windows)
package com.staypro.android.data

import android.content.Context
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.staypro.android.BuildConfig
import com.staypro.android.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val GOOGLE_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
private const val GOOGLE_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
private const val GOOGLE_USERINFO_ENDPOINT = "https://www.googleapis.com/oauth2/v2/userinfo"
private const val GOOGLE_DRIVE_FILES_ENDPOINT = "https://www.googleapis.com/drive/v3/files"
private const val GOOGLE_DRIVE_UPLOAD_ENDPOINT = "https://www.googleapis.com/upload/drive/v3/files"

private const val GOOGLE_OAUTH_SCOPES =
    "https://www.googleapis.com/auth/drive.appdata https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/userinfo.profile"

@Serializable
private data class GoogleTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long = 3600L,
)

@Serializable
private data class GoogleUserInfo(
    val email: String = "",
    val name: String = "",
)

@Serializable
private data class DriveFileList(
    val files: List<DriveFileMeta> = emptyList(),
)

@Serializable
private data class DriveFileMeta(
    val id: String,
    val name: String,
    val size: String? = null,
    @SerialName("modifiedTime") val modifiedTime: String? = null,
)

data class GoogleAuthResult(
    val email: String,
    val name: String,
    val message: String,
)

class GoogleDriveSyncClient(
    private val db: StayProDatabase,
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun resolveClientCreds(): Pair<String, String> {
        val savedId = db.getSetting("gdrive_client_id").trim()
        val savedSecret = db.getSetting("gdrive_client_secret").trim()
        val cid = savedId.ifEmpty { BuildConfig.GOOGLE_CLIENT_ID.trim() }
        require(cid.isNotEmpty()) {
            "Google OAuth Client ID belum diatur. Impor file client_secret.json terlebih dahulu."
        }
        val csec = savedSecret.ifEmpty { BuildConfig.GOOGLE_CLIENT_SECRET.trim() }
        return cid to csec
    }

    private fun enc(raw: String): String = URLEncoder.encode(raw, "UTF-8")

    private fun parseQuery(target: String): Map<String, String> {
        val q = target.substringAfter('?', "")
        if (q.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in q.split('&')) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                out[k] = v
            }
        }
        return out
    }

    /**
     * Login Google 1-Klik via Chrome Custom Tabs + Loopback PKCE S256 (menggunakan Client ID proyek Stay Pro
     * yang sama persis dengan Windows, lalu otomatis kembali ke aplikasi via deep-link `staypro://oauth-done`).
     */
    suspend fun signInWithGoogle(activityContext: Context): GoogleAuthResult = withContext(Dispatchers.IO) {
        val (clientId, clientSecret) = resolveClientCreds()

        val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        serverSocket.soTimeout = 180_000
        val port = serverSocket.localPort
        val redirectUri = "http://127.0.0.1:$port/oauth2/callback"

        val verifier = PkceHelper.generateCodeVerifier()
        val challenge = PkceHelper.pkceCodeChallenge(verifier)
        val stateToken = UUID.randomUUID().toString().replace("-", "")

        val authUrl = "$GOOGLE_AUTH_ENDPOINT?" +
            "client_id=${enc(clientId)}" +
            "&redirect_uri=${enc(redirectUri)}" +
            "&response_type=code" +
            "&scope=${enc(GOOGLE_OAUTH_SCOPES)}" +
            "&access_type=offline" +
            "&prompt=consent" +
            "&code_challenge=${enc(challenge)}" +
            "&code_challenge_method=S256" +
            "&state=${enc(stateToken)}"

        withContext(Dispatchers.Main) {
            val customTabs = CustomTabsIntent.Builder().setShowTitle(true).build()
            customTabs.launchUrl(activityContext, Uri.parse(authUrl))
        }

        val params: Map<String, String> = serverSocket.use { srv ->
            srv.accept().use { client ->
                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                val firstLine = reader.readLine().orEmpty()
                val target = firstLine.split(' ').getOrNull(1) ?: "/"
                val parsed = parseQuery(target)

                val ok = parsed["error"] == null && !parsed["code"].isNullOrBlank()
                val title = if (ok) "Login Google berhasil!" else "Login Google dibatalkan"
                val sub = if (ok) {
                    "Mengembalikan ke aplikasi Stay Pro..."
                } else {
                    "Silakan kembali ke aplikasi Stay Pro."
                }
                val html = """
                    <!doctype html><html><head><meta charset="utf-8">
                    <meta http-equiv="refresh" content="0;url=staypro://oauth-done">
                    <meta name="viewport" content="width=device-width,initial-scale=1">
                    </head><body style="font-family:sans-serif;background:#0e0f11;color:#f0f0f2;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:24px;text-align:center">
                    <div><h2>$title</h2><p style="color:#a4a8b2">$sub</p>
                    <a href="staypro://oauth-done" style="display:inline-block;margin-top:12px;padding:12px 20px;border-radius:8px;background:#e86a24;color:#fff;text-decoration:none;font-weight:600">Buka Stay Pro</a>
                    </div></body></html>
                """.trimIndent()
                val bodyBytes = html.toByteArray(Charsets.UTF_8)
                val response = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bodyBytes.size}\r\nConnection: close\r\n\r\n"
                client.getOutputStream().apply {
                    write(response.toByteArray(Charsets.US_ASCII))
                    write(bodyBytes)
                    flush()
                }
                parsed
            }
        }

        params["error"]?.let { err -> throw IllegalStateException("Login dibatalkan: $err") }
        require(params["state"] == stateToken) { "State OAuth tidak cocok — silakan ulangi login." }
        val code = params["code"]?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Kode otorisasi Google tidak diterima.")

        val formBuilder = FormBody.Builder()
            .add("client_id", clientId)
            .add("code", code)
            .add("code_verifier", verifier)
            .add("grant_type", "authorization_code")
            .add("redirect_uri", redirectUri)
        if (clientSecret.isNotEmpty()) formBuilder.add("client_secret", clientSecret)

        val tokenReq = Request.Builder().url(GOOGLE_TOKEN_ENDPOINT).post(formBuilder.build()).build()
        val tokenBody = http.newCall(tokenReq).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("Penukaran token gagal (${resp.code}): $text")
            text
        }
        val token = StayProJson.decodeFromString<GoogleTokenResponse>(tokenBody)

        val userReq = Request.Builder()
            .url(GOOGLE_USERINFO_ENDPOINT)
            .header("Authorization", "Bearer ${token.accessToken}")
            .build()
        val userBody = http.newCall(userReq).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string().orEmpty() else "{}"
        }
        val userInfo = runCatching { StayProJson.decodeFromString<GoogleUserInfo>(userBody) }
            .getOrDefault(GoogleUserInfo())

        val expiresAt = Instant.now().epochSecond + (token.expiresIn - 60L).coerceAtLeast(60L)
        db.setSetting("gdrive_access_token", token.accessToken)
        if (!token.refreshToken.isNullOrBlank()) {
            db.setSetting("gdrive_refresh_token", token.refreshToken)
        }
        db.setSetting("gdrive_token_expires_at", expiresAt.toString())
        db.setSetting("gdrive_email", userInfo.email)
        db.setSetting("gdrive_name", userInfo.name.ifBlank { userInfo.email })

        runCatching { syncNow() }

        GoogleAuthResult(
            email = userInfo.email,
            name = userInfo.name.ifBlank { userInfo.email },
            message = "Terhubung ke Google Drive sebagai ${userInfo.email}",
        )
    }

    @Synchronized
    fun disconnectGoogle() {
        listOf(
            "gdrive_access_token",
            "gdrive_refresh_token",
            "gdrive_token_expires_at",
            "gdrive_email",
            "gdrive_name",
            "gdrive_cloud_files_json",
            "gdrive_synced_devices_json",
            "last_sync_at",
        ).forEach { db.setSetting(it, "") }
    }

    private fun ensureAccessToken(): String {
        val current = db.getSetting("gdrive_access_token").trim()
        val exp = db.getSetting("gdrive_token_expires_at").toLongOrNull() ?: 0L
        if (current.isNotEmpty() && Instant.now().epochSecond < exp) return current

        val refresh = db.getSetting("gdrive_refresh_token").trim()
        require(refresh.isNotEmpty()) { "Belum login Google Drive." }
        val (clientId, clientSecret) = resolveClientCreds()

        val form = FormBody.Builder()
            .add("client_id", clientId)
            .add("refresh_token", refresh)
            .add("grant_type", "refresh_token")
            .apply { if (clientSecret.isNotEmpty()) add("client_secret", clientSecret) }
            .build()
        val req = Request.Builder().url(GOOGLE_TOKEN_ENDPOINT).post(form).build()
        val body = http.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("Refresh token Google gagal (${resp.code}): $text")
            text
        }
        val tok = StayProJson.decodeFromString<GoogleTokenResponse>(body)
        val newExp = Instant.now().epochSecond + (tok.expiresIn - 60L).coerceAtLeast(60L)
        db.setSetting("gdrive_access_token", tok.accessToken)
        db.setSetting("gdrive_token_expires_at", newExp.toString())
        return tok.accessToken
    }

    private fun listAppDataFiles(accessToken: String): List<DriveFileMeta> {
        val url = "$GOOGLE_DRIVE_FILES_ENDPOINT?spaces=appDataFolder&fields=files(id,name,size,modifiedTime)&pageSize=100"
        val req = Request.Builder().url(url).header("Authorization", "Bearer $accessToken").build()
        val body = http.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("Gagal membaca appDataFolder (${resp.code}): $text")
            text
        }
        return StayProJson.decodeFromString<DriveFileList>(body).files
    }

    private fun downloadFileText(accessToken: String, fileId: String): String {
        val req = Request.Builder()
            .url("$GOOGLE_DRIVE_FILES_ENDPOINT/$fileId?alt=media")
            .header("Authorization", "Bearer $accessToken")
            .build()
        return http.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("Gagal mengunduh berkas Drive (${resp.code})")
            text
        }
    }

    private fun upsertAppDataJson(
        accessToken: String,
        existingId: String?,
        fileName: String,
        jsonContent: String,
    ) {
        if (existingId != null) {
            val req = Request.Builder()
                .url("$GOOGLE_DRIVE_UPLOAD_ENDPOINT/$existingId?uploadType=media")
                .header("Authorization", "Bearer $accessToken")
                .patch(jsonContent.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Gagal memperbarui $fileName (${resp.code})")
                }
            }
            return
        }

        val boundary = "staypro_${UUID.randomUUID().toString().replace("-", "")}"
        val metadata = """{"name":"$fileName","parents":["appDataFolder"]}"""
        val multipart = buildString {
            append("--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(metadata)
            append("\r\n--$boundary\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
            append(jsonContent)
            append("\r\n--$boundary--\r\n")
        }
        val req = Request.Builder()
            .url("$GOOGLE_DRIVE_UPLOAD_ENDPOINT?uploadType=multipart")
            .header("Authorization", "Bearer $accessToken")
            .post(multipart.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gagal mengunggah $fileName (${resp.code})")
            }
        }
    }

    suspend fun syncNow(): SyncReport = withContext(Dispatchers.IO) {
        val settings = db.getPublicSettings()
        if (!settings.gdriveConnected) {
            return@withContext SyncReport(false, 0, 0, "Mode lokal aktif (belum login Google Drive).")
        }

        val token = ensureAccessToken()
        val files = listAppDataFiles(token)
        val byName = files.associateBy { it.name }

        // 1. Unggah snapshot scroll Android (perangkat ini saja -> 0 konflik tulis dengan Windows!)
        val mySnap = db.exportDeviceScrollSnapshot(14)
        val myFileName = "$DEVICE_FILE_PREFIX${mySnap.deviceId}.json"
        upsertAppDataJson(
            accessToken = token,
            existingId = byName[myFileName]?.id,
            fileName = myFileName,
            jsonContent = StayProJson.encodeToString(mySnap),
        )

        // 2. Unduh snapshot perangkat lain (Windows & perangkat Android lain)
        val allRemoteSnaps = mutableListOf<DeviceScrollSnapshot>()
        val syncedDevices = mutableListOf("${mySnap.deviceName} (Android)")
        for (f in files) {
            if (f.name.startsWith(DEVICE_FILE_PREFIX) && f.name.endsWith(".json") && f.name != myFileName) {
                runCatching {
                    val txt = downloadFileText(token, f.id)
                    val snap = StayProJson.decodeFromString<DeviceScrollSnapshot>(txt)
                    allRemoteSnaps.add(snap)
                    val osLabel = if (snap.osType.equals("windows", ignoreCase = true)) "Windows" else "Android"
                    syncedDevices.add("${snap.deviceName} ($osLabel)")
                }
            }
        }
        db.replaceRemoteOsScrollSnapshots(allRemoteSnaps)
        val windowsToday = CloudSyncMerger.sumOtherOsScrollForDate(allRemoteSnaps, "windows")

        // 3. Unduh + Merge + Unggah `staypro-shared-state.json`
        val localShared = db.exportSharedStateSnapshot()
        val mergedShared = byName[SHARED_STATE_FILENAME]?.let { meta ->
            val remoteTxt = downloadFileText(token, meta.id)
            val remoteShared = StayProJson.decodeFromString<SharedStateSnapshot>(remoteTxt)
            CloudSyncMerger.mergeSharedState(localShared, remoteShared)
        } ?: localShared

        db.applyMergedSharedState(mergedShared)
        upsertAppDataJson(
            accessToken = token,
            existingId = byName[SHARED_STATE_FILENAME]?.id,
            fileName = SHARED_STATE_FILENAME,
            jsonContent = StayProJson.encodeToString(mergedShared),
        )

        // 4. Catat manifest transparansi penyimpanan cloud
        val updatedFiles = runCatching { listAppDataFiles(token) }.getOrDefault(files)
        val cloudInfo = updatedFiles.map {
            CloudFileInfo(
                name = it.name,
                sizeBytes = it.size?.toLongOrNull() ?: 0L,
                modifiedTime = it.modifiedTime.orEmpty(),
            )
        }
        db.setSetting("gdrive_cloud_files_json", StayProJson.encodeToString(cloudInfo))
        db.setSetting("gdrive_synced_devices_json", StayProJson.encodeToString(syncedDevices.distinct()))
        db.setSetting("last_sync_at", Instant.now().toString())

        SyncReport(
            ok = true,
            pushedBuckets = mySnap.buckets.size,
            windowsScrollToday = windowsToday,
            message = "Sinkronisasi Google Drive selesai (${cloudInfo.size} berkas, Windows hari ini: $windowsToday scroll)",
        )
    }
}
