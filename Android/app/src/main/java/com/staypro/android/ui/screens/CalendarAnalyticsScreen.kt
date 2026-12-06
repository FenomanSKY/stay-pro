// [Diubah oleh Gemini - 2026-12-06] Layar Kalender & Analitik Terpadu Android (Kalender Api/Beku Bulanan, Grafik 7 Hari, Catatan, & Agenda Mendatang)
package com.staypro.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.staypro.android.engine.FlameLevel
import com.staypro.android.engine.MascotState
import com.staypro.android.engine.TaskDifficulty
import com.staypro.android.ui.StayProUiState
import com.staypro.android.ui.StayProViewModel
import com.staypro.android.ui.components.*
import com.staypro.android.ui.theme.LocalStayProColors

private val MONTHS_ID = listOf(
    "Januari", "Februari", "Maret", "April", "Mei", "Juni",
    "Juli", "Agustus", "September", "Oktober", "November", "Desember",
)

@Composable
fun CalendarAnalyticsScreen(
    state: StayProUiState,
    vm: StayProViewModel,
) {
    val c = LocalStayProColors.current
    val cal = state.calendarMonth
    val detail = state.dayDetail
    val dash = state.dashboard

    var noteDraft by remember(detail.date, detail.note) { mutableStateOf(detail.note) }
    var schedTitle by remember(detail.date) { mutableStateOf("") }
    var schedDiff by remember { mutableStateOf(TaskDifficulty.SEDANG) }
    var diffMenuOpen by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("Kalender & analitik", color = c.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("Riwayat api/beku, grafik 7 hari, catatan & jadwal mendatang", color = c.textMuted, fontSize = 12.sp)
            }
        }

        // 1. KALENDER BULANAN
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${MONTHS_ID.getOrElse(cal.month - 1) { "" }} ${cal.year}",
                        color = c.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.shiftCalendarMonth(-1) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Bulan lalu", tint = c.textPrimary)
                        }
                        TextButton(
                            onClick = { vm.selectCalendarDate(dash.todayDate) },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Text("Hari ini", color = c.accent, fontSize = 12.sp)
                        }
                        IconButton(onClick = { vm.shiftCalendarMonth(1) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Bulan depan", tint = c.textPrimary)
                        }
                    }
                }

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach { d ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(d, color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))

                // Grid weeks
                val totalCells = cal.firstWeekdayMon0 + cal.days.size
                val rows = (totalCells + 6) / 7
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (r in 0 until rows) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            for (col in 0 until 7) {
                                val cellIdx = r * 7 + col - cal.firstWeekdayMon0
                                if (cellIdx < 0 || cellIdx >= cal.days.size) {
                                    Spacer(modifier = Modifier.weight(1f).height(46.dp))
                                } else {
                                    val day = cal.days[cellIdx]
                                    val isSel = day.date == state.selectedDate
                                    val (bg, bd) = when {
                                        day.frozenDays > 0 -> c.frostSoft to c.frostBorder
                                        day.flameLevel == FlameLevel.BERAPI_API -> c.accentSoft to c.accentBorder
                                        day.flameLevel == FlameLevel.API_SEDANG -> c.amberSoft to c.amberBorder
                                        day.flameLevel == FlameLevel.ABU_GOSONG -> c.bgRaised to c.borderStrong
                                        else -> c.bgCanvas to c.border
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .border(
                                                width = if (isSel) 1.5.dp else 1.dp,
                                                color = if (isSel) c.accent else bd,
                                                shape = RoundedCornerShape(8.dp),
                                            )
                                            .clickable { vm.selectCalendarDate(day.date) }
                                            .padding(4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "${day.dayOfMonth}",
                                            color = if (day.isToday) c.accent else c.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = if (day.isToday || isSel) FontWeight.Bold else FontWeight.Medium,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            if (day.tasksTotal > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (day.hasPriorityTask) c.amber else c.positive),
                                                )
                                            }
                                            if (day.notePreview != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(c.focus),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LegendDot("Berapi-api", c.accent)
                    LegendDot("Sedang", c.amber)
                    LegendDot("Beku", c.frost)
                    LegendDot("Catatan", c.focus)
                }
            }
        }

        // 2. GRAFIK ANALITIK 7 HARI (ANDROID + WINDOWS)
        item {
            val total7 = dash.history7d.sumOf { it.totalScroll }
            val avg7Val = total7.toDouble() / dash.history7d.size.coerceAtLeast(1)
            val avg7Text = String.format(java.util.Locale.US, "%.1f", avg7Val).removeSuffix(".0")
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Analitik scroll 7 hari", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "Total $total7 · Rata2 $avg7Text/h",
                        color = c.textMuted,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot("Android", c.accent)
                    LegendDot("Windows", c.focus)
                    LegendDot("Batas (${dash.settings.dailyScrollLimit})", c.amber)
                }
                Spacer(Modifier.height(8.dp))
                SevenDayScrollChart(
                    history = dash.history7d,
                    dailyLimit = dash.settings.dailyScrollLimit,
                )
            }
        }

        // 3. INSPEKTOR TANGGAL TERPILIH (CATATAN + QUEST TANGGAL ITU)
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Detail ${detail.date}",
                            color = c.textPrimary,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val sub = when {
                            detail.isFuture -> "Tanggal mendatang (rencana quest & catatan)"
                            detail.score != null -> "${detail.score.flameLevel.label} · ${detail.score.totalScroll} scroll · ${detail.score.dailyExpEarned} XP"
                            else -> "Belum ada rekaman skor pada tanggal ini"
                        }
                        Text(sub, color = c.textSecondary, fontSize = 12.sp)
                    }
                    SoraMascotImage(
                        mascotState = detail.score?.mascotState ?: MascotState.MASCOT_NORMAL,
                        modifier = Modifier.size(38.dp),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text("Catatan tanggal ini", color = c.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder = { Text("Tulis catatan evaluasi atau rencana tanggal ini...", fontSize = 12.5.sp) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = { vm.saveDayNote(detail.date, noteDraft) },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text("Simpan catatan", fontSize = 12.5.sp)
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(10.dp))
                Text("Quest pada ${detail.date}", color = c.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = schedTitle,
                        onValueChange = { schedTitle = it },
                        placeholder = { Text("Jadwalkan quest...", fontSize = 12.5.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Box {
                        OutlinedButton(
                            onClick = { diffMenuOpen = true },
                            border = BorderStroke(1.dp, c.borderStrong),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(schedDiff.rankCode, color = c.textPrimary, fontFamily = FontFamily.Monospace)
                        }
                        DropdownMenu(expanded = diffMenuOpen, onDismissRequest = { diffMenuOpen = false }) {
                            TaskDifficulty.entries.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text("${d.rankCode} · ${d.label} (+${d.defaultExp} XP)") },
                                    onClick = {
                                        schedDiff = d
                                        diffMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            if (schedTitle.isNotBlank()) {
                                vm.addTask(schedTitle, schedDiff, false, detail.date)
                                schedTitle = ""
                            }
                        },
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Tambah quest", tint = c.accent)
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (detail.tasks.isEmpty()) {
                    Text("Belum ada quest di tanggal ini.", color = c.textMuted, fontSize = 12.sp)
                } else {
                    detail.tasks.forEach { task ->
                        TaskRowItem(
                            task = task,
                            onToggle = { vm.toggleTask(task.id) },
                            onDelete = { vm.deleteTask(task.id) },
                        )
                    }
                }
            }
        }

        // 4. AGENDA MENDATANG
        item {
            SectionCard {
                Text("Agenda mendatang", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                if (dash.upcoming.isEmpty()) {
                    Text("Belum ada tugas atau catatan terjadwal mendatang.", color = c.textMuted, fontSize = 12.5.sp)
                } else {
                    dash.upcoming.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.selectCalendarDate(item.date) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = item.date.takeLast(5),
                                color = c.textMuted,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            if (item.difficulty != null) {
                                RankChip(item.difficulty.rankCode)
                            } else {
                                StatusTag("Catatan", c.focusSoft, c.focusBorder, c.focus)
                            }
                            Text(
                                text = item.title,
                                color = c.textPrimary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: androidx.compose.ui.graphics.Color) {
    val c = LocalStayProColors.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Text(label, color = c.textSecondary, fontSize = 11.sp)
    }
}
