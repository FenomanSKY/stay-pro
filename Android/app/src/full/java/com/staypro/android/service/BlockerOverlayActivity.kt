// [Diubah oleh Gemini - 2026-12-06] Layar penuh pemblokir doomscrolling & Focus Mode dengan Maskot Sora + klaim saran aktivitas XP
package com.staypro.android.service

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.staypro.android.MainActivity
import com.staypro.android.StayProApp
import com.staypro.android.engine.MascotState
import com.staypro.android.ui.components.SoraMascotImage
import com.staypro.android.ui.components.StatusTag
import com.staypro.android.ui.components.XpPill
import com.staypro.android.ui.theme.LocalStayProColors
import com.staypro.android.ui.theme.StayProTheme

class BlockerOverlayActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PLATFORM = "extra_platform"
        const val EXTRA_IS_FOCUS = "extra_is_focus"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as StayProApp
        val platformName = intent.getStringExtra(EXTRA_PLATFORM) ?: "Video Pendek"
        val isFocus = intent.getBooleanExtra(EXTRA_IS_FOCUS, false)

        setContent {
            val dash = remember { app.database.getDashboard(false) }
            var sugIndex by remember { mutableIntStateOf(0) }
            var claimedMsg by remember { mutableStateOf<String?>(null) }

            StayProTheme(darkTheme = dash.settings.darkTheme) {
                val c = LocalStayProColors.current
                val currentSug = dash.suggestions.getOrNull(
                    if (dash.suggestions.isEmpty()) 0 else sugIndex % dash.suggestions.size
                )

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = c.bgCanvas,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(118.dp)
                                .background(c.bgCard, RoundedCornerShape(22.dp))
                                .padding(10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SoraMascotImage(
                                mascotState = if (isFocus) MascotState.MASCOT_FOCUS else MascotState.MASCOT_BOSAN,
                                modifier = Modifier.size(96.dp),
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        StatusTag(
                            text = if (isFocus) "Mode Fokus Aktif · $platformName ditahan" else "Batas Scroll Tercapai · $platformName",
                            bg = if (isFocus) c.focusSoft else c.negativeSoft,
                            border = if (isFocus) c.focusBorder else c.negativeBorder,
                            fg = if (isFocus) c.focus else c.negative,
                        )

                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (isFocus) "Sora menjaga fokus Anda" else "Waktunya berhenti scroll sebentar",
                            color = c.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Scroll gabungan hari ini: ${dash.scroll.total} / ${dash.settings.dailyScrollLimit} " +
                                "(Android ${dash.scroll.android} · Windows ${dash.scroll.windows})",
                            color = c.textSecondary,
                            fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                        )

                        if (currentSug != null) {
                            Spacer(Modifier.height(22.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = c.bgCard),
                                border = BorderStroke(1.dp, c.borderStrong),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Saran aktivitas pengganti",
                                            color = c.textMuted,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        XpPill("+${currentSug.expReward} XP", earned = false)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = currentSug.title,
                                        color = c.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                val res = app.database.chooseSuggestion(currentSug.id)
                                                app.notifyStateChanged()
                                                claimedMsg = "Keren! +${res.expDelta} XP ditambahkan ke Sora."
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = c.positive,
                                                contentColor = c.bgSidebar,
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text("Lakukan (+${currentSug.expReward} XP)", fontWeight = FontWeight.SemiBold)
                                        }
                                        OutlinedButton(
                                            onClick = { sugIndex += 1 },
                                            border = BorderStroke(1.dp, c.borderStrong),
                                            shape = RoundedCornerShape(10.dp),
                                        ) {
                                            Text("Ganti", color = c.textPrimary)
                                        }
                                    }
                                    if (claimedMsg != null) {
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = claimedMsg!!,
                                            color = c.positive,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(22.dp))
                        Button(
                            onClick = {
                                startActivity(
                                    Intent(this@BlockerOverlayActivity, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                    }
                                )
                                finish()
                            },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Buka Beranda Stay Pro", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}
