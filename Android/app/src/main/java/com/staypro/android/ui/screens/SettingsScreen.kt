// [Diubah oleh Gemini - 2026-12-06] Layar Koneksi & Pengaturan Android (Sensor Aksesibilitas, Google Drive appDataFolder, Transparansi Penyimpanan & Backup JSON)
package com.staypro.android.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.staypro.android.service.DoomscrollAccessibilityService
import com.staypro.android.ui.StayProUiState
import com.staypro.android.ui.StayProViewModel
import com.staypro.android.ui.components.SectionCard
import com.staypro.android.ui.components.StatusTag
import com.staypro.android.ui.components.formatBytesKb
import com.staypro.android.ui.theme.LocalStayProColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    state: StayProUiState,
    vm: StayProViewModel,
) {
    val c = LocalStayProColors.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dash = state.dashboard
    val settings = dash.settings
    val st = dash.storage

    var scrollLimit by remember(settings.dailyScrollLimit) { mutableStateOf(settings.dailyScrollLimit.toString()) }
    var expTarget by remember(settings.dailyExpTarget) { mutableStateOf(settings.dailyExpTarget.toString()) }
    var deviceName by remember(settings.deviceName) { mutableStateOf(settings.deviceName) }

    val sensorEnabled = remember(state.dashboard) { DoomscrollAccessibilityService.isServiceEnabled(ctx) }
    val overlayAllowed = remember(state.dashboard) { Settings.canDrawOverlays(ctx) }

    val oauthJsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { vm.importGoogleOauthJson(it) }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = vm.exportBackupJson()
                runCatching {
                    ctx.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { vm.importBackupJson(it) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Koneksi & pengaturan", color = c.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text("Sensor Android, Google Drive, & penyimpanan lokal", color = c.textMuted, fontSize = 12.sp)
                }
                IconButton(onClick = { vm.toggleDarkTheme() }) {
                    Icon(
                        imageVector = if (settings.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Ganti tema",
                        tint = c.textSecondary,
                    )
                }
            }
        }

        // 1. IZIN SENSOR ANDROID (ACCESSIBILITY + OVERLAY)
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Sensor Scroll Android", color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    StatusTag(
                        text = if (sensorEnabled) "Aktif" else "Belum aktif",
                        bg = if (sensorEnabled) c.positiveSoft else c.amberSoft,
                        border = if (sensorEnabled) c.positiveBorder else c.amberBorder,
                        fg = if (sensorEnabled) c.positive else c.amber,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Memantau scroll TikTok, YouTube Shorts, dan Instagram Reels (debounce 650 ms) serta menahan akses saat Mode Fokus atau batas harian habis.",
                    color = c.textSecondary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (sensorEnabled) c.bgRaised else c.accent,
                            contentColor = if (sensorEnabled) c.textPrimary else c.accentInk,
                        ),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(if (sensorEnabled) "Aksesibilitas (Aktif)" else "Aktifkan Sensor", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                ctx.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${ctx.packageName}"),
                                    )
                                )
                            }
                        },
                        border = BorderStroke(1.dp, c.borderStrong),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(if (overlayAllowed) "Overlay OK" else "Izin Overlay", color = c.textPrimary, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { vm.simulateScroll("yt_shorts", 5) },
                    border = BorderStroke(1.dp, c.borderStrong),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Uji sensor (+5 Shorts)", color = c.textPrimary, fontSize = 12.sp)
                }
            }
        }

        // 2. SINKRONISASI GOOGLE DRIVE (appDataFolder — 1:1 WINDOWS)
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Sinkronisasi Google Drive", color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    StatusTag(
                        text = if (settings.gdriveConnected) "Terhubung" else "Mode lokal",
                        bg = if (settings.gdriveConnected) c.positiveSoft else c.bgRaised,
                        border = if (settings.gdriveConnected) c.positiveBorder else c.border,
                        fg = if (settings.gdriveConnected) c.positive else c.textSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))

                if (settings.gdriveConnected) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.bgCanvas)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                    ) {
                        Text(settings.gdriveName.ifBlank { "Akun Google" }, color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(settings.gdriveEmail, color = c.textSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Sinkron terakhir: ${settings.lastSyncAt?.take(19)?.replace("T", " ") ?: "Belum pernah"}",
                            color = c.textMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.triggerSync(false) },
                            enabled = !state.isSyncing,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.isSyncing) "Menyinkronkan..." else "Sync sekarang", fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.disconnectGoogle() },
                            border = BorderStroke(1.dp, c.negativeBorder),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Keluar akun", color = c.negative, fontSize = 12.5.sp)
                        }
                    }

                    // Berkas di appDataFolder
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.bgCanvas)
                            .border(1.dp, c.border, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Berkas Google Drive (appDataFolder)", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Text("${st.cloudFiles.size} berkas", color = c.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                        if (st.syncedDevices.isNotEmpty()) {
                            Text(
                                text = "Perangkat: ${st.syncedDevices.joinToString(" · ")}",
                                color = c.textSecondary,
                                fontSize = 11.5.sp,
                            )
                        }
                        st.cloudFiles.take(5).forEach { f ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(c.bgRaised)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = f.name,
                                    color = c.textPrimary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(formatBytesKb(f.sizeBytes), color = c.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Masuk dengan akun Google yang sama dengan Windows agar hitungan scroll, quest, EXP, dan catatan otomatis menyatu di appDataFolder pribadi Anda.",
                        color = c.textSecondary,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    if (settings.gdriveClientConfigured) {
                        Button(
                            onClick = { vm.signInWithGoogle(ctx) },
                            enabled = !state.isSigningIn,
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = if (state.isSigningIn) "Menunggu browser..." else "Masuk dengan Google",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { oauthJsonPicker.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, c.borderStrong),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.textPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (settings.gdriveClientConfigured) "Ganti file client_secret.json" else "Impor file client_secret.json",
                            color = c.textPrimary,
                            fontSize = 12.5.sp,
                        )
                    }
                }
            }
        }

        // 3. PENYIMPANAN LOKAL (SQLITE) + CADANGKAN / PULIHKAN JSON
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        Text("Penyimpanan lokal (SQLite)", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("${st.localDbSizeKb} KB", color = c.textMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${st.tasksCount} quest · ${st.notesCount} catatan · ${st.xpEntriesCount} entri XP · siap offline",
                    color = c.textSecondary,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { backupExportLauncher.launch("stay-pro-backup-${dash.todayDate}.json") },
                        border = BorderStroke(1.dp, c.borderStrong),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.textPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("Cadangkan JSON", color = c.textPrimary, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { backupImportLauncher.launch(arrayOf("application/json", "*/*")) },
                        border = BorderStroke(1.dp, c.borderStrong),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(16.dp), tint = c.textPrimary)
                        Spacer(Modifier.width(6.dp))
                        Text("Pulihkan JSON", color = c.textPrimary, fontSize = 12.sp)
                    }
                }
            }
        }

        // 4. TARGET HARIAN & NAMA PERANGKAT
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Target harian & perangkat", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { vm.resetOnboarding() }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("Panduan awal", color = c.accent, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = scrollLimit,
                        onValueChange = { scrollLimit = it.filter(Char::isDigit) },
                        label = { Text("Batas scroll", fontSize = 11.5.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = expTarget,
                        onValueChange = { expTarget = it.filter(Char::isDigit) },
                        label = { Text("Target XP", fontSize = 11.5.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it },
                    label = { Text("Nama perangkat Android", fontSize = 11.5.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        vm.updateLimits(
                            scrollLimit.toIntOrNull() ?: 40,
                            (expTarget.toIntOrNull() ?: 100).coerceIn(10, 10_000),
                            deviceName,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Simpan pengaturan", fontSize = 12.5.sp)
                }
            }
        }
    }
}
