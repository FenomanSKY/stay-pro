// [Diubah oleh Gemini - 2026-12-06] Layar Onboarding Login Terarah 2 Langkah Android (1-Klik Google Drive + Preset Target Harian + Pintas Sensor)
package com.staypro.android.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.staypro.android.engine.MascotState
import com.staypro.android.service.DoomscrollAccessibilityService
import com.staypro.android.ui.StayProUiState
import com.staypro.android.ui.StayProViewModel
import com.staypro.android.ui.components.SectionCard
import com.staypro.android.ui.components.SoraMascotImage
import com.staypro.android.ui.components.StatusTag
import com.staypro.android.ui.theme.LocalStayProColors

private data class TargetPreset(val name: String, val desc: String, val scroll: Int, val exp: Int)

@Composable
fun OnboardingScreen(
    state: StayProUiState,
    vm: StayProViewModel,
) {
    val c = LocalStayProColors.current
    val ctx = LocalContext.current
    val settings = state.dashboard.settings

    var step by remember { mutableIntStateOf(1) }
    var scrollLimitText by remember { mutableStateOf(settings.dailyScrollLimit.toString()) }
    var expTargetText by remember { mutableStateOf(settings.dailyExpTarget.toString()) }
    val sensorActive = remember(state.dashboard) { DoomscrollAccessibilityService.isServiceEnabled(ctx) }

    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { vm.importGoogleOauthJson(it) }
        }
    }

    val presets = remember {
        listOf(
            TargetPreset("Santai", "Mulai perlahan", 60, 80),
            TargetPreset("Seimbang", "Direkomendasikan", 40, 100),
            TargetPreset("Fokus ketat", "Detoks & XP cepat", 20, 150),
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCanvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Topbar + Step Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoraMascotImage(
                    mascotState = MascotState.MASCOT_NORMAL,
                    assetOverride = "sora-app-icon.svg",
                    modifier = Modifier.size(34.dp),
                )
                Column {
                    Text("Stay Pro", color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Setup Awal Terarah", color = c.textMuted, fontSize = 11.5.sp)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusTag(
                    text = if (step == 1) "1/2 Cloud" else "2/2 Target",
                    bg = c.accentSoft,
                    border = c.accentBorder,
                    fg = c.accent,
                )
                IconButton(onClick = { vm.toggleDarkTheme() }) {
                    Icon(
                        imageVector = if (settings.darkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Ganti tema",
                        tint = c.textSecondary,
                    )
                }
            }
        }

        if (step == 1) {
            // Hero
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.bgCard)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    SoraMascotImage(MascotState.MASCOT_NORMAL, modifier = Modifier.size(58.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Selamat datang di Stay Pro",
                        color = c.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Sinkronkan scroll, quest MMORPG, EXP, dan catatan Anda otomatis antara HP Android dan Windows.",
                        color = c.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Sinkronisasi Google Drive", color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    StatusTag("Gratis · 0 Server", c.positiveSoft, c.positiveBorder, c.positive)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Data tersimpan aman di folder tersembunyi appDataFolder pada Google Drive pribadi Anda. Login dengan akun Google yang sama dengan Windows.",
                    color = c.textSecondary,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
                Spacer(Modifier.height(14.dp))

                when {
                    settings.gdriveConnected -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(c.positiveSoft)
                                .border(1.dp, c.positiveBorder, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        ) {
                            Column {
                                Text("Terhubung ke Google Drive", color = c.positive, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(settings.gdriveEmail, color = c.textPrimary, fontSize = 12.5.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = { step = 2 },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Lanjut atur target harian", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    settings.gdriveClientConfigured -> {
                        Button(
                            onClick = { vm.signInWithGoogle(ctx) { step = 2 } },
                            enabled = !state.isSigningIn,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            if (state.isSigningIn) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = c.accentInk)
                                Spacer(Modifier.width(8.dp))
                                Text("Menunggu browser...")
                            } else {
                                Text("Masuk dengan Google", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "Build lokal ini belum memiliki Client ID tertanam. Impor file client_secret_*.json yang sama dari Windows, atau lanjut Mode Lokal dulu:",
                            color = c.textMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { jsonPicker.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            border = BorderStroke(1.dp, c.borderStrong),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp), tint = c.textPrimary)
                            Spacer(Modifier.width(8.dp))
                            Text("Impor file client_secret.json", color = c.textPrimary)
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { step = 2 },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                border = BorderStroke(1.dp, c.borderStrong),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text("Lanjut Mode Lokal dulu", color = c.textPrimary)
            }
        } else {
            // STEP 2: Target Harian + Pintas Sensor
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.bgCard)
                        .border(1.dp, c.border, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    SoraMascotImage(MascotState.MASCOT_BERAPI, modifier = Modifier.size(58.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Atur target harian bersama Sora",
                        color = c.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Pilih ritme harian Anda. Kedua angka ini selalu bisa diubah kapan saja.",
                        color = c.textSecondary,
                        fontSize = 13.sp,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { p ->
                    val active = scrollLimitText == p.scroll.toString() && expTargetText == p.exp.toString()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) c.accentSoft else c.bgCard)
                            .border(1.dp, if (active) c.accent else c.border, RoundedCornerShape(12.dp))
                            .clickable {
                                scrollLimitText = p.scroll.toString()
                                expTargetText = p.exp.toString()
                            }
                            .padding(10.dp),
                    ) {
                        Text(p.name, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(p.desc, color = c.textMuted, fontSize = 11.sp, maxLines = 2)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${p.scroll} · ${p.exp} XP",
                            color = if (active) c.accent else c.textSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            SectionCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = scrollLimitText,
                        onValueChange = { scrollLimitText = it.filter(Char::isDigit) },
                        label = { Text("Batas scroll/hari", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = expTargetText,
                        onValueChange = { expTargetText = it.filter(Char::isDigit) },
                        label = { Text("Target XP/hari", fontSize = 12.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = if (sensorActive) c.positive else c.amber, modifier = Modifier.size(18.dp))
                        Text("Sensor Scroll Android", color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    }
                    StatusTag(
                        text = if (sensorActive) "Aktif" else "Opsional",
                        bg = if (sensorActive) c.positiveSoft else c.amberSoft,
                        border = if (sensorActive) c.positiveBorder else c.amberBorder,
                        fg = if (sensorActive) c.positive else c.amber,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Aktifkan layanan Aksesibilitas Stay Pro agar TikTok, YT Shorts, dan IG Reels terhitung otomatis.",
                    color = c.textSecondary,
                    fontSize = 12.sp,
                )
                if (!sensorActive) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        border = BorderStroke(1.dp, c.borderStrong),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Buka Pengaturan Aksesibilitas", color = c.textPrimary, fontSize = 12.5.sp)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { step = 1 },
                    modifier = Modifier.height(46.dp),
                    border = BorderStroke(1.dp, c.borderStrong),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Kembali", color = c.textPrimary)
                }
                Button(
                    onClick = {
                        val sVal = scrollLimitText.toIntOrNull() ?: 40
                        val eVal = (expTargetText.toIntOrNull() ?: 100).coerceIn(10, 10_000)
                        vm.completeOnboarding(sVal, eVal)
                    },
                    modifier = Modifier.weight(1f).height(46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Mulai bersama Sora", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
