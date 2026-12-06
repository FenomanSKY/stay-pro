// [Diubah oleh Gemini - 2026-12-06] Layar Beranda Stay Pro Android (Sora Hero, Level RPG, Daily EXP Bar, Kuota Scroll Android+Windows, Focus Mode, & Quest Rank E-S)
package com.staypro.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.staypro.android.data.TaskItem
import com.staypro.android.engine.FlameLevel
import com.staypro.android.engine.TaskDifficulty
import com.staypro.android.ui.StayProUiState
import com.staypro.android.ui.StayProViewModel
import com.staypro.android.ui.components.*
import com.staypro.android.ui.theme.LocalStayProColors

@Composable
fun HomeScreen(
    state: StayProUiState,
    vm: StayProViewModel,
) {
    val c = LocalStayProColors.current
    val dash = state.dashboard
    val rpg = dash.rpg

    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskDiff by remember { mutableStateOf(TaskDifficulty.SEDANG) }
    var newTaskPrio by remember { mutableStateOf(false) }
    var diffMenuOpen by remember { mutableStateOf(false) }
    var editingExpTarget by remember { mutableStateOf(false) }
    var expTargetDraft by remember(rpg.dailyExpTarget) { mutableStateOf(rpg.dailyExpTarget.toString()) }

    val activeSug = dash.suggestions.getOrNull(
        if (dash.suggestions.isEmpty()) 0 else state.suggestionIndex % dash.suggestions.size
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + Character Plate Compact
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Beranda produktivitas", color = c.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${dash.todayDate} · Batas ${dash.settings.dailyScrollLimit} scroll · Target ${rpg.dailyExpTarget} XP",
                        color = c.textMuted,
                        fontSize = 12.sp,
                    )
                }
                IconButton(onClick = { vm.refresh(false) }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Muat ulang", tint = c.textSecondary)
                }
            }
        }

        // 1. SORA HERO + CHARACTER LEVEL + DAILY QUEST EXP BAR + STREAK
        item {
            val (flameBg, flameBorder, flameFg) = when (dash.flameLevel) {
                FlameLevel.BERAPI_API -> Triple(c.accentSoft, c.accentBorder, c.accent)
                FlameLevel.API_SEDANG -> Triple(c.amberSoft, c.amberBorder, c.amber)
                FlameLevel.ABU_GOSONG -> Triple(c.bgRaised, c.borderStrong, c.textSecondary)
            }
            val lvlRatio = rpg.levelExpCurrent.toFloat() / rpg.levelExpNeeded.coerceAtLeast(1).toFloat()
            val dailyRatio = rpg.dailyExpEarned.toFloat() / rpg.dailyExpTarget.coerceAtLeast(1).toFloat()

            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.bgCanvas)
                            .border(1.dp, c.border, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        SoraMascotImage(dash.mascotState, modifier = Modifier.size(68.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatusTag(dash.flameLevel.label, flameBg, flameBorder, flameFg)
                            StatusTag("Streak ${dash.streakCount}h", c.bgCanvas, c.borderStrong, c.textPrimary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Lv. ${rpg.level} · ${rpg.title}",
                                color = c.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            RankChip(rpg.rankBadge)
                        }
                        Spacer(Modifier.height(4.dp))
                        GradientProgressTrack(
                            progress = lvlRatio,
                            startColor = c.accent,
                            endColor = c.amber,
                            heightDp = 6,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${rpg.levelExpCurrent}/${rpg.levelExpNeeded} XP · Total ${rpg.totalExp} XP",
                            color = c.textMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(dash.mascotMicrocopy, color = c.textSecondary, fontSize = 12.5.sp, lineHeight = 17.sp)

                // Daily Quest EXP Bar
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.bgCanvas)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Poin harian", color = c.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            StatusTag(
                                text = rpg.dailyRank,
                                bg = if (rpg.dailyClear) c.positiveSoft else c.bgRaised,
                                border = if (rpg.dailyClear) c.positiveBorder else c.border,
                                fg = if (rpg.dailyClear) c.positive else c.textSecondary,
                            )
                        }
                        Text(
                            text = "${rpg.dailyExpEarned} / ${rpg.dailyExpTarget} XP",
                            color = if (rpg.dailyClear) c.positive else c.textPrimary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    GradientProgressTrack(
                        progress = dailyRatio,
                        startColor = if (rpg.dailyClear) c.positive else c.accent,
                        endColor = c.amber,
                        heightDp = 8,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Tugas +${rpg.dailyTaskExp} · Aktivitas +${rpg.dailyActivityExp} · Fokus +${rpg.dailyFocusExp}",
                            color = c.textMuted,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        Text(
                            text = if (editingExpTarget) "Batal" else "Atur",
                            color = c.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.clickable { editingExpTarget = !editingExpTarget },
                        )
                    }
                    if (editingExpTarget) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = expTargetDraft,
                                onValueChange = { expTargetDraft = it.filter(Char::isDigit) },
                                label = { Text("Target XP/hari", fontSize = 11.sp) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    val v = (expTargetDraft.toIntOrNull() ?: 100).coerceIn(10, 10_000)
                                    vm.updateDailyExpTarget(v)
                                    editingExpTarget = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text("Simpan")
                            }
                        }
                    }
                }

                // Freeze meter 3 slot
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Batas beku: ${dash.frozenDays}/${dash.settings.maxFrozenDays} hari",
                        color = c.textMuted,
                        fontSize = 11.5.sp,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in 1..dash.settings.maxFrozenDays.coerceAtLeast(3)) {
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (i <= dash.frozenDays) c.frost else c.bgRaised),
                            )
                        }
                    }
                }
            }
        }

        // 2. KUOTA SCROLL HARIAN GABUNGAN (ANDROID + WINDOWS)
        item {
            val lim = dash.settings.dailyScrollLimit.coerceAtLeast(1)
            val ratio = dash.scroll.total.toFloat() / lim.toFloat()
            val (badgeText, bBg, bBd, bFg) = when (dash.alertLevel) {
                "blocked" -> listOf("Terkunci", c.negativeSoft, c.negativeBorder, c.negative)
                "warn_80" -> listOf("Peringatan 80%", c.amberSoft, c.amberBorder, c.amber)
                else -> listOf("Aman", c.positiveSoft, c.positiveBorder, c.positive)
            }
            val barCol = when (dash.alertLevel) {
                "blocked" -> c.negative
                "warn_80" -> c.amber
                else -> c.positive
            }

            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Scroll harian gabungan", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    StatusTag(badgeText as String, bBg as androidx.compose.ui.graphics.Color, bBd as androidx.compose.ui.graphics.Color, bFg as androidx.compose.ui.graphics.Color)
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${dash.scroll.total}",
                        color = c.textPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = "/ ${dash.settings.dailyScrollLimit} scroll",
                        color = c.textMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
                GradientProgressTrack(progress = ratio, startColor = barCol, endColor = barCol, heightDp = 7)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.bgCanvas)
                        .border(1.dp, c.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Android: ${dash.scroll.android}", color = c.textPrimary, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace)
                    Text("Windows: ${dash.scroll.windows}", color = c.textPrimary, fontSize = 12.5.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "TikTok ${dash.scroll.tiktok} · Shorts ${dash.scroll.ytShorts} · Reels ${dash.scroll.igReels}",
                    color = c.textMuted,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        // 3. FOCUS MODE
        item {
            val active = dash.activeFocus
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Focus Mode", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    StatusTag(
                        text = if (active != null) "Terkunci · +${active.targetMinutes * 2} XP" else "+2 XP/mnt",
                        bg = if (active != null) c.focusSoft else c.bgRaised,
                        border = if (active != null) c.focusBorder else c.border,
                        fg = if (active != null) c.focus else c.textSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (active != null) {
                    Text(
                        text = formatTimerSec(active.remainingSec),
                        color = c.focus,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.finishFocus(completed = true) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = c.positive, contentColor = c.bgSidebar),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Selesai (+${active.targetMinutes * 2} XP)", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.finishFocus(completed = false) },
                            border = BorderStroke(1.dp, c.negativeBorder),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Batalkan", color = c.negative, fontSize = 12.5.sp)
                        }
                    }
                } else {
                    Text(
                        text = "Tahan TikTok, YT Shorts, dan IG Reels selama sesi berlangsung. Selesai tuntas memberi bonus EXP.",
                        color = c.textSecondary,
                        fontSize = 12.5.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.startFocus(25) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("25 mnt", fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.startFocus(15) },
                            border = BorderStroke(1.dp, c.borderStrong),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("15 mnt", color = c.textPrimary, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.startFocus(45) },
                            border = BorderStroke(1.dp, c.borderStrong),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("45 mnt", color = c.textPrimary, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }

        // 4. QUEST HARI INI (MMORPG RANK E-S)
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Quest hari ini", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${dash.tasks.count { it.isCompleted }}/${dash.tasks.size} tuntas",
                        color = c.textMuted,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = newTaskTitle,
                    onValueChange = { newTaskTitle = it },
                    placeholder = { Text("Tambah quest baru hari ini...", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        OutlinedButton(
                            onClick = { diffMenuOpen = true },
                            border = BorderStroke(1.dp, c.borderStrong),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "${newTaskDiff.rankCode} · ${newTaskDiff.label} (+${newTaskDiff.defaultExp} XP)",
                                color = c.textPrimary,
                                fontSize = 12.sp,
                            )
                        }
                        DropdownMenu(expanded = diffMenuOpen, onDismissRequest = { diffMenuOpen = false }) {
                            TaskDifficulty.entries.forEach { d ->
                                DropdownMenuItem(
                                    text = { Text("${d.rankCode} · ${d.label} (+${d.defaultExp} XP)") },
                                    onClick = {
                                        newTaskDiff = d
                                        diffMenuOpen = false
                                    },
                                )
                            }
                        }
                    }
                    FilterChip(
                        selected = newTaskPrio,
                        onClick = { newTaskPrio = !newTaskPrio },
                        label = { Text("Prioritas", fontSize = 12.sp) },
                        leadingIcon = if (newTaskPrio) {
                            { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(14.dp), tint = c.amber) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = c.bgCard,
                            labelColor = c.textSecondary,
                            selectedContainerColor = c.amberSoft,
                            selectedLabelColor = c.amber,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = newTaskPrio,
                            borderColor = c.borderStrong,
                            selectedBorderColor = c.amberBorder,
                        ),
                    )
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (newTaskTitle.isNotBlank()) {
                                vm.addTask(newTaskTitle, newTaskDiff, newTaskPrio)
                                newTaskTitle = ""
                                newTaskPrio = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tambah", fontSize = 12.5.sp)
                    }
                }

                Spacer(Modifier.height(10.dp))
                if (dash.tasks.isEmpty()) {
                    Text(
                        text = "Belum ada quest hari ini. Tambahkan 1 quest untuk menyalakan status Berapi-api.",
                        color = c.textMuted,
                        fontSize = 12.5.sp,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        dash.tasks.forEach { task ->
                            TaskRowItem(
                                task = task,
                                onToggle = { vm.toggleTask(task.id) },
                                onDelete = { vm.deleteTask(task.id) },
                            )
                        }
                    }
                }
            }
        }

        // 5. SARAN AKTIVITAS PENGGANTI
        if (activeSug != null) {
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Aktivitas pengganti scroll", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        XpPill("+${activeSug.expReward} XP", earned = false)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(activeSug.title, color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.chooseSuggestion(activeSug.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.positive, contentColor = c.bgSidebar),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Lakukan (+${activeSug.expReward} XP)", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.nextSuggestion() },
                            border = BorderStroke(1.dp, c.borderStrong),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("Ganti saran", color = c.textPrimary, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskRowItem(
    task: TaskItem,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalStayProColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (task.isCompleted) c.positive else c.bgCanvas)
                .border(1.5.dp, if (task.isCompleted) c.positive else c.borderStrong, RoundedCornerShape(6.dp))
                .clickable { onToggle() },
            contentAlignment = Alignment.Center,
        ) {
            if (task.isCompleted) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = c.bgSidebar, modifier = Modifier.size(14.dp))
            }
        }
        RankChip(task.difficulty.rankCode)
        if (task.isPriority && !task.isCompleted) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(c.amber))
        }
        Text(
            text = task.title,
            color = if (task.isCompleted) c.textMuted else c.textPrimary,
            fontSize = 13.5.sp,
            textDecoration = if (task.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).clickable { onToggle() },
        )
        XpPill("+${task.expReward}", earned = task.isCompleted)
        IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus", tint = c.textMuted, modifier = Modifier.size(16.dp))
        }
    }
}
