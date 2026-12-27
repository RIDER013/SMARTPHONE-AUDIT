package com.rider.smartphoneaudit.app.navigation

import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rider.smartphoneaudit.R
import com.rider.smartphoneaudit.core.data.AuditDatabase
import com.rider.smartphoneaudit.core.data.SettingsRepository
import com.rider.smartphoneaudit.feature.screens.*
import kotlinx.coroutines.launch

private data class AuditShortcut(val title: String, val detail: String, val icon: ImageVector, val testId: String)

@Composable
fun AppNavGraph(screens: Map<String, ModuleScreen>, settingsRepository: SettingsRepository, database: AuditDatabase) {
    val navController = rememberNavController()
    val current = navController.currentBackStackEntryAsState().value?.destination?.route ?: AppDestination.startRoute
    val isSquareBot = current == "square_ai_bot"
    val settingsFlow = remember(settingsRepository) { settingsRepository.settings }
    val settings by settingsFlow.collectAsState(initial = com.rider.smartphoneaudit.core.data.AppSettings())
    val scope = rememberCoroutineScope()
    val tabs = listOf(
        Triple(AppDestination.DASHBOARD.route, stringResource(R.string.nav_home), Icons.Default.Assessment),
        Triple(AppDestination.HARDWARE_INSPECTION.route, stringResource(R.string.nav_inspect), Icons.Default.DisplaySettings),
        Triple(AppDestination.DEVICE_PASSPORT.route, stringResource(R.string.nav_passport), Icons.Default.Assessment),
        Triple(AppDestination.REPAIR_SHOP.route, stringResource(R.string.nav_shop), Icons.Default.HomeRepairService)
    )
    val activeTab = when (current) {
        AppDestination.HARDWARE_INSPECTION.route -> AppDestination.HARDWARE_INSPECTION.route
        AppDestination.DEVICE_PASSPORT.route -> AppDestination.DEVICE_PASSPORT.route
        AppDestination.REPAIR_SHOP.route -> AppDestination.REPAIR_SHOP.route
        else -> AppDestination.DASHBOARD.route
    }
    val isDark = settings.theme != "LIGHT"

    Scaffold(
        containerColor = if (isSquareBot) Color.Black else MaterialTheme.colorScheme.background,
        topBar = {
            if (!isSquareBot) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                    .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        val next = when (settings.language) {
                            "SYSTEM", "MARATHI" -> "ENGLISH"
                            "ENGLISH" -> "HINDI"
                            else -> "MARATHI"
                        }
                        scope.launch { settingsRepository.setLanguage(next) }
                    },
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    colors = ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface)
                ) {
                    Text(when (settings.language) { "HINDI" -> "HI"; "MARATHI" -> "MR"; "ENGLISH" -> "EN"; else -> "EN / HI / MR" },
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { scope.launch { settingsRepository.setTheme(if (isDark) "LIGHT" else "DARK") } },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                        colors = ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Icon(if (isDark) Icons.Default.LightMode else Icons.Default.NightsStay, null, Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isDark) stringResource(R.string.theme_light) else stringResource(R.string.theme_dark), style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { navController.navigate("square_ai_bot") { launchSingleTop = true } }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.SmartToy, contentDescription = stringResource(R.string.square_ai_bot), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { navController.navigate(AppDestination.SETTINGS_QUALITY.route) { launchSingleTop = true } }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            }
        },
        bottomBar = {
            if (!isSquareBot) {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    .padding(top = 5.dp, bottom = 7.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                tabs.forEach { (route, title, icon) ->
                    val selected = activeTab == route
                    Column(
                        Modifier.weight(1f).clickable {
                            if (route == AppDestination.startRoute) navController.popBackStack(AppDestination.startRoute, inclusive = false)
                        else navController.navigate(route) {
                            launchSingleTop = true
                            restoreState = true
                            popUpTo(AppDestination.startRoute) { saveState = true }
                        }
                        }.padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(Modifier.size(30.dp).background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) {
                            Icon(icon, null, Modifier.size(16.dp), tint = if (selected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(title, style = MaterialTheme.typography.labelSmall, color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            }
        }
    ) { padding ->
        NavHost(navController = navController, startDestination = AppDestination.startRoute, modifier = if (isSquareBot) Modifier.fillMaxSize() else Modifier.padding(padding), enterTransition = { EnterTransition.None }, exitTransition = { ExitTransition.None }, popEnterTransition = { EnterTransition.None }, popExitTransition = { ExitTransition.None }) {
            composable(AppDestination.DASHBOARD.route) {
                AuditHomeScreen(database) { requested ->
                    val route = when {
                        requested == "rider_test_assistant" -> requested
                        requested.startsWith("test_shortcut/") -> requested
                        else -> AppDestination.resolve(requested)
                    }
                    if (route == AppDestination.startRoute) navController.popBackStack(AppDestination.startRoute, inclusive = false)
                    else navController.navigate(route) { launchSingleTop = true }
                }
            }
            composable("square_ai_bot") { SquareAiBotScreen() }
            composable("rider_test_assistant") {
                RiderTestAssistantScreen(database, LocalContext.current) { requested ->
                    val target = AppDestination.resolve(requested)
                    if (target == AppDestination.startRoute) navController.popBackStack(AppDestination.startRoute, inclusive = false)
                    else navController.navigate(target) { launchSingleTop = true }
                }
            }
            composable("test_shortcut/{testId}") { entry ->
                ShortcutTestScreen(entry.arguments?.getString("testId").orEmpty())
            }
            composable(AppDestination.HARDWARE_INSPECTION.route) {
                TestsHubScreen {
                    val screen = screens[AppDestination.HARDWARE_INSPECTION.route]
                    if (screen != null) screen { requested ->
                        val target = AppDestination.resolve(requested)
                        if (target == AppDestination.startRoute) navController.popBackStack(AppDestination.startRoute, inclusive = false)
                        else navController.navigate(target) { launchSingleTop = true }
                    }
                }
            }
            AppDestination.entries.filter { it.route !in setOf(AppDestination.DASHBOARD.route, AppDestination.HARDWARE_INSPECTION.route) }.forEach { destination ->
                composable(destination.route) {
                    val screen = screens[destination.route]
                    if (screen != null) screen { requested ->
                        val target = AppDestination.resolve(requested)
                        if (target == AppDestination.startRoute) navController.popBackStack(AppDestination.startRoute, inclusive = false)
                        else navController.navigate(target) { launchSingleTop = true }
                    }
                    else Text(stringResource(R.string.navigation_screen_unavailable), Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun AuditHomeScreen(database: AuditDatabase, navigate: (String) -> Unit) {
    val sessionsFlow = remember(database) { database.inspectionDao().observeAll() }
    val recordsFlow = remember(database) { database.auditTestRecordDao().observeAll() }
    val sessions by sessionsFlow.collectAsState(initial = emptyList())
    val records by recordsFlow.collectAsState(initial = emptyList())
    val recordsByInspection = remember(records) { records.groupBy { it.inspectionId } }
    var selectedHistoryId by remember { mutableStateOf<Long?>(null) }
    var query by remember { mutableStateOf("") }
    val shortcuts = listOf(
        AuditShortcut(stringResource(R.string.display_uniformity), stringResource(R.string.display_short_instruction), Icons.Default.DisplaySettings, "display"),
        AuditShortcut(stringResource(R.string.touch_grid_30), stringResource(R.string.touch_grid_short_description), Icons.Default.TouchApp, "touch"),
        AuditShortcut(stringResource(R.string.camera_diagnostics), stringResource(R.string.camera_shortcut_description), Icons.Default.CameraAlt, "camera"),
        AuditShortcut(stringResource(R.string.audio_shortcut_title), stringResource(R.string.audio_shortcut_description), Icons.Default.GraphicEq, "audio"),
        AuditShortcut(stringResource(R.string.sensor_shortcut_title), stringResource(R.string.sensor_shortcut_description), Icons.Default.BatteryChargingFull, "sensors"),
        AuditShortcut(stringResource(R.string.connectivity), stringResource(R.string.connectivity_short_instruction), Icons.Default.Wifi, "connectivity")
    )
    val filtered = shortcuts.filter { (it.title + it.detail).contains(query, ignoreCase = true) }
    val passed = records.count { it.status in setOf("PASS", "MEASURED", "GUIDED") }
    val failed = records.count { it.status == "FAIL" }
    val skipped = records.count { it.status == "SKIPPED" }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(5.dp))
        Text(stringResource(R.string.nav_home), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(13.dp))
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.search_diagnostics), color = MaterialTheme.colorScheme.onSurfaceVariant) },
            leadingIcon = { Icon(Icons.Default.Assessment, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            singleLine = true, shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = MaterialTheme.colorScheme.surface, focusedContainerColor = MaterialTheme.colorScheme.surface, unfocusedBorderColor = Color.Transparent, focusedBorderColor = MaterialTheme.colorScheme.outline))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().clickable { navigate(AppDestination.HARDWARE_INSPECTION.route) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) { Text(records.size.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Build.MANUFACTURER + " " + Build.MODEL, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sessions.size.toString() + " saved inspections · " + passed + " passed · " + failed + " failed · " + skipped + " skipped", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TapHint(stringResource(R.string.tap_hint_start))
        Button(onClick = { navigate("rider_test_assistant") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(2.dp)) { Text(stringResource(R.string.run_full_audit)) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        filtered.forEachIndexed { index, item ->
            Row(Modifier.fillMaxWidth().clickable { navigate("test_shortcut/${item.testId}") }.padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(2.dp)), contentAlignment = Alignment.Center) { Icon(item.icon, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurface) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                    Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(R.string.open), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(7.dp)); Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (index < filtered.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(start = 50.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.more_tools), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { navigate(AppDestination.CORE_ENGINES.route) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(2.dp)) { Text(stringResource(R.string.nav_engines)) }
            OutlinedButton(onClick = { navigate(AppDestination.SMART_INTELLIGENCE.route) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(2.dp)) { Text(stringResource(R.string.nav_insights)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { navigate(AppDestination.REPAIR_INTELLIGENCE.route) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(2.dp)) { Text(stringResource(R.string.nav_compare)) }
            OutlinedButton(onClick = { navigate(AppDestination.SETTINGS_QUALITY.route) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(2.dp)) { Text(stringResource(R.string.nav_settings)) }
        }
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.history_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (sessions.isEmpty()) Text(stringResource(R.string.no_inspections_saved), color = MaterialTheme.colorScheme.onSurfaceVariant)
        sessions.take(10).forEach { session ->
            val sessionRecords = recordsByInspection[session.id].orEmpty()
            val p = sessionRecords.count { it.status in setOf("PASS", "MEASURED", "GUIDED") }
            val f = sessionRecords.count { it.status == "FAIL" }
            val s = sessionRecords.count { it.status == "SKIPPED" }
            Row(Modifier.fillMaxWidth().clickable { selectedHistoryId = if (selectedHistoryId == session.id) null else session.id }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(session.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(stringResource(R.string.history_counts, p, f, s), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(if (session.isCompleted) stringResource(R.string.completed) else stringResource(R.string.in_progress), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp)); Text(if (selectedHistoryId == session.id) "−" else "›", style = MaterialTheme.typography.titleLarge)
            }
            if (selectedHistoryId == session.id) {
                Column(Modifier.fillMaxWidth().padding(start = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.history_results_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (sessionRecords.isEmpty()) Text(stringResource(R.string.history_no_results), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else sessionRecords.forEach { record ->
                        val label = when (record.status) {
                            "PASS", "MEASURED", "GUIDED" -> stringResource(R.string.assistant_passed_recorded)
                            "FAIL" -> stringResource(R.string.assistant_failed_label)
                            "SKIPPED" -> stringResource(R.string.assistant_skipped_label)
                            "UNAVAILABLE" -> stringResource(R.string.assistant_unavailable_label)
                            "INCONCLUSIVE" -> stringResource(R.string.assistant_inconclusive_label)
                            else -> record.status
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(stringResource(R.string.history_result_line, record.testName, label), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            if (record.details.isNotBlank()) Text(record.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Spacer(Modifier.height(20.dp))
    }
}
@Composable
private fun TestsHubScreen(content: @Composable () -> Unit) {
    var showDisplay by remember { mutableStateOf(false) }
    var showTouch by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showDisplay = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(2.dp)) { Text(stringResource(R.string.display_uniformity)) }
            OutlinedButton(onClick = { showTouch = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(2.dp)) { Text(stringResource(R.string.touch_grid_30)) }
        }
        Box(Modifier.weight(1f)) { content() }
    }
    if (showDisplay) DisplayUniformityDialog { showDisplay = false }
    if (showTouch) TouchGridDialog { showTouch = false }
}

@Composable
private fun DisplayUniformityDialog(onClose: () -> Unit) {
    val colours = listOf(Color.Black, Color.White, Color(0xFFEF4444), Color(0xFF22C55E), Color(0xFF3B82F6))
    val labels = listOf(stringResource(R.string.display_black), stringResource(R.string.display_white), stringResource(R.string.display_red), stringResource(R.string.display_green), stringResource(R.string.display_blue))
    var index by remember { mutableIntStateOf(0) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        ImmersiveHomeDialogSystemUi()
        Box(Modifier.fillMaxSize().background(colours[index]).clickable { index = (index + 1) % colours.size }) {
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).background(Color.Black.copy(alpha = 0.78f), RoundedCornerShape(2.dp)).padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(labels[index], color = Color.White, style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.tap_to_cycle), color = Color.White, style = MaterialTheme.typography.labelSmall)
                Text(stringResource(R.string.exit), color = Color.Black, modifier = Modifier.background(Color.White, RoundedCornerShape(2.dp)).clickable { onClose() }.padding(horizontal = 12.dp, vertical = 5.dp), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ImmersiveHomeDialogSystemUi() {
    val dialogView = LocalView.current
    val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
    val oldSystemUi = dialogWindow?.decorView?.systemUiVisibility ?: 0
    SideEffect {
        dialogWindow?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        dialogWindow?.decorView?.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }
    DisposableEffect(dialogWindow) {
        onDispose { dialogWindow?.decorView?.systemUiVisibility = oldSystemUi }
    }
}

@Composable
private fun TouchGridDialog(onClose: () -> Unit) {
    var touched by remember { mutableStateOf(setOf<Int>()) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val dialogView = LocalView.current
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        val oldSystemUi = dialogWindow?.decorView?.systemUiVisibility ?: 0
        SideEffect {
            dialogWindow?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            dialogWindow?.decorView?.systemUiVisibility =
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
        DisposableEffect(dialogWindow) {
            onDispose { dialogWindow?.decorView?.systemUiVisibility = oldSystemUi }
        }
        Column(Modifier.fillMaxSize().background(Color.Black).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.touch_grid_progress_title, touched.size), color = Color.White, style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onClose) { Text(stringResource(R.string.exit), color = Color.White) }
            }
            TouchGridSurface(modifier = Modifier.weight(1f).fillMaxWidth(), touchedCells = touched, onCellTouched = { touched = touched + it }, activeColor = Color(0xFF279B69), inactiveColor = Color(0xFF303030), gridColor = Color.White.copy(alpha = 0.8f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.marked_count, touched.size), color = Color.White)
                TextButton(onClick = { touched = emptySet() }) { Text(stringResource(R.string.reset), color = Color.White) }
                TextButton(onClick = onClose) { Text(stringResource(R.string.exit), color = Color.White) }
            }
        }
    }
}

@Composable
private fun ShortcutTestScreen(testId: String) {
    val context = LocalContext.current
    var openDialog by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            when (testId) {
                "display" -> stringResource(R.string.display_uniformity)
                "touch" -> stringResource(R.string.touch_grid_30)
                "camera" -> stringResource(R.string.camera_diagnostics)
                "audio" -> stringResource(R.string.audio_shortcut_title)
                "sensors" -> stringResource(R.string.sensor_shortcut_title)
                else -> stringResource(R.string.connectivity)
            },
            style = MaterialTheme.typography.headlineSmall
        )
        when (testId) {
            "camera" -> CameraMicrophoneDiagnostics(context, "camera")
            "audio" -> {
                AdditionalHardwareDiagnostics(context)
                CameraMicrophoneDiagnostics(context, "audio")
            }
            "sensors" -> {
                BatteryChargingDiagnostics(context)
                AdditionalHardwareDiagnostics(context)
            }
            "connectivity" -> ConnectivityDiagnostics(context)
            "display" -> {
                Text(stringResource(R.string.display_short_instruction))
                Button(onClick = { openDialog = true }) { Text(stringResource(R.string.start_display_test)) }
            }
            "touch" -> AdvancedTouchDiagnostics()
            else -> Text(stringResource(R.string.select_test_from_home))
        }
    }
    if (openDialog && testId == "display") DisplayUniformityDialog { openDialog = false }
}
