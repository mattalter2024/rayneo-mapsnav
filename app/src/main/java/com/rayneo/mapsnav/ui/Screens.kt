package com.rayneo.mapsnav.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rayneo.mapsnav.data.ArrowStyle
import com.rayneo.mapsnav.data.HudLayoutStyle
import com.rayneo.mapsnav.data.NavHudFrame
import com.rayneo.mapsnav.data.NavInstruction
import com.rayneo.mapsnav.data.RawCaptureEntry
import com.rayneo.mapsnav.data.TravelMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RayNeoMapsNavApp(
    viewModel: MainViewModel,
    onRequestPostPermission: () -> Unit
) {
    val ui by viewModel.uiState.collectAsState()
    var activeTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = null,
                            tint = WaveguideGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "RayNeo MapsNav",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = TextPrimary
                            )
                            val subtitle = when {
                                ui.live.isDemoRunning -> "Demo Route Active (${ui.demoStepIndex}/${ui.demoTotalSteps})"
                                ui.live.isPaused -> "HUD Paused"
                                !ui.hasListenerAccess -> "Setup Needed • Enable Notification Access"
                                ui.live.currentInstruction != null -> "Live • Streaming Google Maps to iO"
                                ui.live.listenerConnected -> "Armed • Waiting for Google Maps"
                                else -> "Ready • Start Google Maps Navigation"
                            }
                            Text(
                                text = subtitle,
                                fontSize = 11.sp,
                                color = if (ui.hasListenerAccess) WaveguideBright else WarningAmber
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.pushCurrentOrTest() }) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Push to RayNeo iO",
                            tint = WaveguideGreen
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBg)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark) {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = { Icon(Icons.Default.Directions, contentDescription = "Nav HUD") },
                    label = { Text("Nav HUD") }
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Setup & Debug") },
                    label = { Text("Setup & Debug") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (ui.statusBanner != null) {
                StatusBannerCard(
                    text = ui.statusBanner!!,
                    isError = ui.isErrorBanner,
                    onDismiss = { viewModel.clearBanner() }
                )
            }

            if (activeTab == 0) {
                NavHudTab(
                    ui = ui,
                    viewModel = viewModel,
                    onRequestPostPermission = onRequestPostPermission
                )
            } else {
                SetupAndDebugTab(
                    ui = ui,
                    viewModel = viewModel,
                    onRequestPostPermission = onRequestPostPermission
                )
            }
        }
    }
}

@Composable
private fun NavHudTab(
    ui: MainUiState,
    viewModel: MainViewModel,
    onRequestPostPermission: () -> Unit
) {
    var destinationText by rememberSaveable { mutableStateOf("") }
    var travelMode by rememberSaveable { mutableStateOf(TravelMode.DRIVING) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Permission alerts if missing
        if (!ui.hasListenerAccess || !ui.hasPostPermission) {
            item {
                PermissionsCard(
                    hasListenerAccess = ui.hasListenerAccess,
                    hasPostPermission = ui.hasPostPermission,
                    onOpenListenerSettings = { viewModel.openNotificationListenerSettings() },
                    onRequestPostPermission = onRequestPostPermission
                )
            }
        }

        // Live RayNeo iO Waveguide Preview
        item {
            WaveguideHudPreviewCard(
                frame = ui.previewFrame,
                isLive = ui.live.currentInstruction != null,
                isDemo = ui.live.isDemoRunning,
                isPaused = ui.live.isPaused,
                pushCount = ui.live.pushCount,
                lastPushReason = ui.live.lastPushReason,
                arrowStyle = ui.settings.arrowStyle
            )
        }

        // Primary controls row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { viewModel.pushCurrentOrTest() },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WaveguideGreen,
                        contentColor = Color(0xFF042112)
                    )
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Push Now", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = { viewModel.toggleDemoRoute() },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, if (ui.live.isDemoRunning) WarningAmber else WaveguideGreen)
                ) {
                    Icon(
                        imageVector = if (ui.live.isDemoRunning) Icons.Default.Stop else Icons.Default.Route,
                        contentDescription = null,
                        tint = if (ui.live.isDemoRunning) WarningAmber else WaveguideBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (ui.live.isDemoRunning) "Stop Demo" else "Demo Route",
                        color = if (ui.live.isDemoRunning) WarningAmber else WaveguideBright
                    )
                }
            }
        }

        // Secondary controls: Pause + Clear HUD
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { viewModel.togglePause() },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, WaveguideDim)
                ) {
                    Icon(
                        imageVector = if (ui.live.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (ui.live.isPaused) "Resume HUD" else "Pause HUD", color = TextPrimary)
                }

                OutlinedButton(
                    onClick = { viewModel.clearHudNow() },
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, WaveguideDim)
                ) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Clear HUD", color = TextSecondary)
                }
            }
        }

        // Quick Launch Google Maps card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                border = BorderStroke(1.dp, WaveguideDim),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Quick Launch Google Maps",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "Start turn-by-turn navigation in Google Maps — turns stream to your RayNeo iO automatically in the background.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )

                    OutlinedTextField(
                        value = destinationText,
                        onValueChange = { destinationText = it },
                        placeholder = { Text("Destination (or leave blank to open Maps)", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = { viewModel.launchGoogleMaps(destinationText, travelMode) }
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TravelMode.entries.forEach { mode ->
                                val selected = travelMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = { travelMode = mode },
                                    label = { Text(mode.label, fontSize = 12.sp) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = when (mode) {
                                                TravelMode.DRIVING -> Icons.Default.DirectionsCar
                                                TravelMode.WALKING -> Icons.Default.DirectionsWalk
                                                TravelMode.CYCLING -> Icons.Default.DirectionsBike
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = WaveguideDim,
                                        selectedLabelColor = WaveguideBright,
                                        selectedLeadingIconColor = WaveguideBright
                                    )
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.launchGoogleMaps(destinationText, travelMode) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SurfaceElevated,
                            contentColor = WaveguideBright
                        ),
                        border = BorderStroke(1.dp, WaveguideGreen)
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (destinationText.isBlank()) "Open Google Maps" else "Navigate in Google Maps",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Recent Turns History
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Captured Turns",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = TextSecondary
                )
                Text(
                    text = "${ui.live.pushCount} pushed",
                    fontSize = 12.sp,
                    color = WaveguideBright
                )
            }
        }

        if (ui.live.recentHistory.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "No navigation turns captured yet. Tap \"Demo Route\" above to test your RayNeo iO display immediately, or start navigating in Google Maps.",
                        fontSize = 13.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(ui.live.recentHistory) { item ->
                TurnHistoryRow(item = item, arrowStyle = ui.settings.arrowStyle)
            }
        }
    }
}

@Composable
private fun PermissionsCard(
    hasListenerAccess: Boolean,
    hasPostPermission: Boolean,
    onOpenListenerSettings: () -> Unit,
    onRequestPostPermission: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF261E0D)),
        border = BorderStroke(1.dp, WarningAmber),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Quick Permissions Needed",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = WarningAmber
                )
            }

            if (!hasListenerAccess) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("1. Notification Access", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                        Text("Reads live Google Maps turn-by-turn alerts.", fontSize = 11.sp, color = TextSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onOpenListenerSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = WarningAmber, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Enable", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (!hasPostPermission) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("2. Post Notifications", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary)
                        Text("Sends formatted HUD cards to RayNeo AI.", fontSize = 11.sp, color = TextSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onRequestPostPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = WarningAmber, contentColor = Color.Black),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Allow", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WaveguideHudPreviewCard(
    frame: NavHudFrame?,
    isLive: Boolean,
    isDemo: Boolean,
    isPaused: Boolean,
    pushCount: Int,
    lastPushReason: String?,
    arrowStyle: ArrowStyle
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF040A06)),
        border = BorderStroke(1.5.dp, if (isLive && !isPaused) WaveguideGreen else WaveguideDim),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isPaused -> WarningAmber
                                    isLive -> WaveguideGreen
                                    else -> TextSecondary
                                }
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when {
                            isPaused -> "RAYNEO iO HUD • PAUSED"
                            isDemo -> "RAYNEO iO WAVEGUIDE • DEMO"
                            isLive -> "RAYNEO iO WAVEGUIDE • LIVE"
                            else -> "RAYNEO iO WAVEGUIDE PREVIEW"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = WaveguideBright,
                        letterSpacing = 1.sp
                    )
                }

                if (lastPushReason != null) {
                    Text(
                        text = lastPushReason,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = TextSecondary
                    )
                }
            }

            if (frame != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFF082414),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WaveguideGreen.copy(alpha = 0.5f)),
                        modifier = Modifier.size(62.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = frame.maneuver.glyphFor(arrowStyle),
                                fontSize = if (arrowStyle == ArrowStyle.UNICODE) 32.sp else 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = WaveguideBright
                            )
                        }
                    }

                    Spacer(Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = frame.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = WaveguideBright,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        frame.bodyLines.forEach { line ->
                            Text(
                                text = line,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                color = WaveguideGreen.copy(alpha = 0.9f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = WaveguideDim.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isLive) "Active Google Maps feed" else "Sample card (start Maps or Demo)",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
                Text(
                    text = "Pushes: $pushCount",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = WaveguideGreen
                )
            }
        }
    }
}

@Composable
private fun TurnHistoryRow(item: NavInstruction, arrowStyle: ArrowStyle) {
    val timeFmt = remember { SimpleDateFormat("h:mm:ss a", Locale.getDefault()) }
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.maneuver.glyphFor(arrowStyle),
                fontSize = if (arrowStyle == ArrowStyle.UNICODE) 22.sp else 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = WaveguideBright,
                modifier = Modifier.width(42.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = listOf(item.distanceText, item.primaryInstruction)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = listOfNotNull(item.secondaryText, item.etaSummary).joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = timeFmt.format(Date(item.timestampMs)),
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun SetupAndDebugTab(
    ui: MainUiState,
    viewModel: MainViewModel,
    onRequestPostPermission: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // RayNeo iO Connection Checklist
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            border = BorderStroke(1.dp, WaveguideDim),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("RayNeo iO Setup Checklist", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = WaveguideBright)

                ChecklistItem(
                    done = ui.hasListenerAccess,
                    title = "1. Grant Notification Access to RayNeo MapsNav",
                    detail = "Lets this app read Google Maps' live turn-by-turn notification.",
                    actionLabel = "Open Access",
                    onAction = { viewModel.openNotificationListenerSettings() }
                )

                ChecklistItem(
                    done = ui.hasPostPermission,
                    title = "2. Allow RayNeo MapsNav to Post Notifications",
                    detail = "Posts clean waveguide-formatted turn alerts for RayNeo AI.",
                    actionLabel = "Allow",
                    onAction = onRequestPostPermission
                )

                ChecklistItem(
                    done = true,
                    title = "3. Enable \"RayNeo MapsNav\" in RayNeo AI → Notifications",
                    detail = "Keep RayNeo iO paired with the official RayNeo AI app. Turn ON notifications for RayNeo MapsNav (and turn OFF Google Maps there so you don't get duplicates)."
                )

                ChecklistItem(
                    done = true,
                    title = "4. Tip: Android 15/16 Restricted Settings & Live Updates",
                    detail = "If Notification Access is greyed out after sideloading, tap App Info → ⋮ → Allow restricted settings. If Google Maps turns don't appear, open Google Maps App Info → Notifications and disable \"Live Updates\" so standard navigation cards are posted."
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.openAppInfoSettings() },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, WaveguideDim)
                    ) {
                        Text("This App Info", fontSize = 12.sp, color = TextPrimary)
                    }
                    OutlinedButton(
                        onClick = { viewModel.openGoogleMapsAppSettings() },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, WaveguideDim)
                    ) {
                        Text("Maps App Info", fontSize = 12.sp, color = TextPrimary)
                    }
                }
            }
        }

        // HUD Formatting Card
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            border = BorderStroke(1.dp, WaveguideDim),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = WaveguideGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Waveguide HUD Format", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                }

                SwitchRow(
                    title = "Auto-Forward Google Maps to Glasses",
                    subtitle = "Automatically stream turns while Google Maps is navigating",
                    checked = ui.settings.forwardingEnabled,
                    onCheckedChange = { viewModel.setForwardingEnabled(it) }
                )

                Text("Card Layout", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HudLayoutStyle.entries.forEach { layout ->
                        FilterChip(
                            selected = ui.settings.hudLayout == layout,
                            onClick = { viewModel.setHudLayout(layout) },
                            label = { Text(layout.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaveguideDim,
                                selectedLabelColor = WaveguideBright
                            )
                        )
                    }
                }
                Text(ui.settings.hudLayout.description, fontSize = 11.sp, color = TextSecondary)

                Text("Direction Arrows", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArrowStyle.entries.forEach { style ->
                        FilterChip(
                            selected = ui.settings.arrowStyle == style,
                            onClick = { viewModel.setArrowStyle(style) },
                            label = { Text(style.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WaveguideDim,
                                selectedLabelColor = WaveguideBright
                            )
                        )
                    }
                }

                SwitchRow(
                    title = "Show ETA & Remaining Distance",
                    subtitle = "Include arrival time and total trip remaining on HUD card",
                    checked = ui.settings.includeEtaLine,
                    onCheckedChange = { viewModel.setIncludeEtaLine(it) }
                )
            }
        }

        // Smart Throttling & RayNeo Bridge Behavior
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            border = BorderStroke(1.dp, WaveguideDim),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Push Timing & Compatibility", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)

                SwitchRow(
                    title = "Approach Distance Alerts",
                    subtitle = "Re-push at 1 mi, 0.5 mi, 0.25 mi, 650 ft, 330 ft, 150 ft, 65 ft",
                    checked = ui.settings.approachAlertsEnabled,
                    onCheckedChange = { viewModel.setApproachAlertsEnabled(it) }
                )

                SwitchRow(
                    title = "Force Fresh Alert (Cancel & Re-post)",
                    subtitle = "Ensures RayNeo AI detects every turn update as a fresh notification",
                    checked = ui.settings.forceFreshAlert,
                    onCheckedChange = { viewModel.setForceFreshAlert(it) }
                )

                SwitchRow(
                    title = "Auto-Clear HUD When Navigation Ends",
                    subtitle = "Dismisses the HUD notification when you exit Google Maps",
                    checked = ui.settings.autoClearOnEnd,
                    onCheckedChange = { viewModel.setAutoClearOnEnd(it) }
                )

                SwitchRow(
                    title = "Bitmap Turn-Arrow Detection",
                    subtitle = "Reads Google Maps' turn icon when text only shows a street name",
                    checked = ui.settings.useBitmapManeuverFallback,
                    onCheckedChange = { viewModel.setUseBitmapManeuverFallback(it) }
                )

                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Minimum Cooldown", fontSize = 13.sp, color = TextPrimary)
                        Text("${ui.settings.minPushIntervalSec}s", fontSize = 13.sp, color = WaveguideBright, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = ui.settings.minPushIntervalSec.toFloat(),
                        onValueChange = { viewModel.setMinPushIntervalSec(it.roundToInt()) },
                        valueRange = 2f..15f,
                        steps = 12
                    )
                }

                Column {
                    val refreshLabel = if (ui.settings.periodicEtaRefreshSec == 0) "Off"
                    else "${ui.settings.periodicEtaRefreshSec}s"
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Highway ETA Refresh", fontSize = 13.sp, color = TextPrimary)
                        Text(refreshLabel, fontSize = 13.sp, color = WaveguideBright, fontFamily = FontFamily.Monospace)
                    }
                    Slider(
                        value = ui.settings.periodicEtaRefreshSec.toFloat(),
                        onValueChange = {
                            val snapped = (it / 30f).roundToInt() * 30
                            viewModel.setPeriodicEtaRefreshSec(snapped)
                        },
                        valueRange = 0f..180f,
                        steps = 5
                    )
                }
            }
        }

        // Raw Google Maps Capture Inspector
        Card(
            colors = CardDefaults.cardColors(containerColor = SurfaceDark),
            border = BorderStroke(1.dp, WaveguideDim),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Raw Maps Capture Inspector", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                        Text(
                            text = if (ui.live.listenerConnected) "Listener connected" else "Listener idle/disconnected",
                            fontSize = 11.sp,
                            color = if (ui.live.listenerConnected) WaveguideBright else TextSecondary
                        )
                    }
                    TextButton(onClick = { viewModel.clearDebugLog() }) {
                        Text("Clear", color = TextSecondary)
                    }
                }

                if (ui.live.rawCaptures.isEmpty()) {
                    Text(
                        text = "No Google Maps notifications intercepted yet. Start a trip in Google Maps to inspect raw notification fields here.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                } else {
                    ui.live.rawCaptures.forEach { entry ->
                        RawCaptureRow(entry)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChecklistItem(
    done: Boolean,
    title: String,
    detail: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (done) WaveguideGreen else WarningAmber,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Text(detail, fontSize = 11.sp, color = TextSecondary)
        }
        if (actionLabel != null && onAction != null && !done) {
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onAction) {
                Text(actionLabel, color = WaveguideBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = TextSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun RawCaptureRow(entry: RawCaptureEntry) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    Surface(
        color = ObsidianBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (entry.parsedOk) WaveguideDim else Color(0xFF423215))
    ) {
        Column(modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = entry.summary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (entry.parsedOk) WaveguideBright else WarningAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = timeFmt.format(Date(entry.timestampMs)),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    color = TextSecondary
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = entry.details,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                color = TextSecondary,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun StatusBannerCard(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    Surface(
        color = if (isError) Color(0xFF3B1518) else Color(0xFF0E291B),
        border = BorderStroke(1.dp, if (isError) ErrorCoral else WaveguideGreen),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clickable { onDismiss() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = text,
                fontSize = 12.sp,
                color = if (isError) ErrorCoral else WaveguideBright,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text("✕", fontSize = 12.sp, color = TextSecondary)
        }
    }
}
