// [Diubah oleh Gemini - 2026-12-07] MainActivity Stay Pro Android (4 Tab Navigasi, Onboarding Terarah, Deep-Link OAuth, Snackbar Dark Warm Graphite, & auto-hide Floating HUD saat masuk Stay Pro)
package com.staypro.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.staypro.android.engine.MascotState
import com.staypro.android.service.DoomscrollAccessibilityService
import com.staypro.android.ui.MainTab
import com.staypro.android.ui.StayProViewModel
import com.staypro.android.ui.components.SoraMascotImage
import com.staypro.android.ui.screens.ActivitiesScreen
import com.staypro.android.ui.screens.CalendarAnalyticsScreen
import com.staypro.android.ui.screens.HomeScreen
import com.staypro.android.ui.screens.OnboardingScreen
import com.staypro.android.ui.screens.SettingsScreen
import com.staypro.android.ui.theme.LocalStayProColors
import com.staypro.android.ui.theme.StayProTheme

class MainActivity : ComponentActivity() {
    private val viewModel: StayProViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DoomscrollAccessibilityService.requestHideOverlay()
        enableEdgeToEdge()
        setContent {
            StayProRootApp(viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Saat kembali dari `staypro://oauth-done`, segarkan state dashboard
        viewModel.refresh(false)
    }

    override fun onResume() {
        super.onResume()
        DoomscrollAccessibilityService.requestHideOverlay()
        if (!viewModel.uiState.value.isLoading) {
            viewModel.refresh(false)
        }
    }
}

@Composable
private fun StayProSnackbarHost(
    hostState: SnackbarHostState,
    isLevelUp: Boolean,
) {
    // [Diubah oleh Gemini - 2026-12-06] Selaraskan Snackbar toast ke palet Warm Graphite / Warm Paper agar tidak mencolok putih di mode gelap
    val c = LocalStayProColors.current
    SnackbarHost(
        hostState = hostState,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) { data ->
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = if (isLevelUp) c.bgCard else c.bgRaised,
            border = BorderStroke(1.dp, if (isLevelUp) c.accentBorder else c.borderStrong),
            shadowElevation = 4.dp,
        ) {
            Text(
                text = data.visuals.message,
                color = if (isLevelUp) c.accent else c.textPrimary,
                fontSize = 13.sp,
                fontWeight = if (isLevelUp) FontWeight.SemiBold else FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun StayProRootApp(vm: StayProViewModel) {
    val state by vm.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = msg,
            duration = if (state.toastIsLevelUp) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        vm.clearToast()
    }

    StayProTheme(darkTheme = state.dashboard.settings.darkTheme) {
        val c = LocalStayProColors.current
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(c.bgCanvas),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    SoraMascotImage(
                        mascotState = MascotState.MASCOT_NORMAL,
                        assetOverride = "sora-app-icon.svg",
                        modifier = Modifier.size(64.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = c.accent,
                    )
                }
            }
            return@StayProTheme
        }

        if (!state.dashboard.settings.onboardingCompleted) {
            Scaffold(
                containerColor = c.bgCanvas,
                snackbarHost = { StayProSnackbarHost(snackbarHostState, state.toastIsLevelUp) },
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    OnboardingScreen(state = state, vm = vm)
                }
            }
            return@StayProTheme
        }

        Scaffold(
            containerColor = c.bgCanvas,
            snackbarHost = { StayProSnackbarHost(snackbarHostState, state.toastIsLevelUp) },
            bottomBar = {
                NavigationBar(
                    containerColor = c.bgSidebar,
                    tonalElevation = 0.dp,
                ) {
                    val items = listOf(
                        Triple(MainTab.HOME, "Beranda", Icons.Rounded.Home),
                        Triple(MainTab.CALENDAR, "Kalender", Icons.Rounded.CalendarMonth),
                        Triple(MainTab.ACTIVITIES, "Aktivitas", Icons.Rounded.Explore),
                        Triple(MainTab.SETTINGS, "Koneksi", Icons.Rounded.Tune),
                    )
                    items.forEach { (tab, label, icon) ->
                        val selected = state.selectedTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { vm.selectTab(tab) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = c.accent,
                                selectedTextColor = c.accent,
                                indicatorColor = c.accentSoft,
                                unselectedIconColor = c.textMuted,
                                unselectedTextColor = c.textMuted,
                            ),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                when (state.selectedTab) {
                    MainTab.HOME -> HomeScreen(state = state, vm = vm)
                    MainTab.CALENDAR -> CalendarAnalyticsScreen(state = state, vm = vm)
                    MainTab.ACTIVITIES -> ActivitiesScreen(state = state, vm = vm)
                    MainTab.SETTINGS -> SettingsScreen(state = state, vm = vm)
                }
            }
        }
    }
}
