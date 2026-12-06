// [Diubah oleh Gemini - 2026-12-06] Layar Aktivitas Pengganti Stay Pro Android (tambah side-quest berhadiah XP, filter kategori, & klaim instan)
package com.staypro.android.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.staypro.android.ui.StayProUiState
import com.staypro.android.ui.StayProViewModel
import com.staypro.android.ui.components.SectionCard
import com.staypro.android.ui.components.XpPill
import com.staypro.android.ui.theme.LocalStayProColors

private val CATEGORIES = listOf(
    "semua" to "Semua",
    "fisik" to "Fisik",
    "belajar" to "Belajar",
    "hobi" to "Hobi",
    "sosial" to "Sosial",
    "istirahat" to "Istirahat",
)

private val EXP_CHOICES = listOf(10, 15, 20, 30, 50)

@Composable
fun ActivitiesScreen(
    state: StayProUiState,
    vm: StayProViewModel,
) {
    val c = LocalStayProColors.current
    val dash = state.dashboard

    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("hobi") }
    var expReward by remember { mutableIntStateOf(15) }
    var catMenu by remember { mutableStateOf(false) }
    var expMenu by remember { mutableStateOf(false) }

    val filtered = remember(dash.suggestions, state.activityFilter) {
        if (state.activityFilter == "semua") dash.suggestions
        else dash.suggestions.filter { it.category.equals(state.activityFilter, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column {
                Text("Aktivitas pengganti", color = c.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text("Side-quest sehat berhadiah XP saat batas scroll tercapai", color = c.textMuted, fontSize = 12.sp)
            }
        }

        item {
            SectionCard {
                Text("Tambah aktivitas baru", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("Misal: Latihan gitar 15 menit", fontSize = 13.sp) },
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
                            onClick = { catMenu = true },
                            border = BorderStroke(1.dp, c.borderStrong),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = CATEGORIES.firstOrNull { it.first == category }?.second ?: "Hobi",
                                color = c.textPrimary,
                                fontSize = 12.sp,
                            )
                        }
                        DropdownMenu(expanded = catMenu, onDismissRequest = { catMenu = false }) {
                            CATEGORIES.filter { it.first != "semua" }.forEach { (id, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        category = id
                                        catMenu = false
                                    },
                                )
                            }
                        }
                    }
                    Box {
                        OutlinedButton(
                            onClick = { expMenu = true },
                            border = BorderStroke(1.dp, c.borderStrong),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text("+$expReward XP", color = c.textPrimary, fontSize = 12.sp)
                        }
                        DropdownMenu(expanded = expMenu, onDismissRequest = { expMenu = false }) {
                            EXP_CHOICES.forEach { xp ->
                                DropdownMenuItem(
                                    text = { Text("+$xp XP") },
                                    onClick = {
                                        expReward = xp
                                        expMenu = false
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                vm.addSuggestion(title, category, expReward)
                                title = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = c.accentInk),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan", fontSize = 12.5.sp)
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CATEGORIES.forEach { (id, label) ->
                    val isSelected = state.activityFilter == id
                    FilterChip(
                        selected = isSelected,
                        onClick = { vm.setActivityFilter(id) },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = c.bgCard,
                            labelColor = c.textSecondary,
                            selectedContainerColor = c.accentSoft,
                            selectedLabelColor = c.accent,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = c.borderStrong,
                            selectedBorderColor = c.accentBorder,
                        ),
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { item ->
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = CATEGORIES.firstOrNull { it.first == item.category }?.second ?: item.category,
                                color = c.textMuted,
                                fontSize = 11.5.sp,
                            )
                            Text("·", color = c.textMuted)
                            Text("Dipilih ${item.timesChosen}x", color = c.textMuted, fontSize = 11.5.sp)
                            XpPill("+${item.expReward} XP", earned = false)
                        }
                    }
                    Button(
                        onClick = { vm.chooseSuggestion(item.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.positive, contentColor = c.bgSidebar),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text("Klaim", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
