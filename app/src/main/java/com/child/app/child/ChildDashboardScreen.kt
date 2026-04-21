package com.child.app.child

import android.content.Intent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.child.app.AccountSettingsActivity
import com.child.app.R
import com.child.app.ui.theme.ChildControlTheme
import com.child.app.ui.theme.TextPrimary
import com.child.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

// GridLineColor remains constant or could be themed if needed
val GridLineColor = Color(0xFFE0E0E0)
val AppGreen = Color(0xFF00C853)

enum class DashboardTab {
    Stats, Risks, Location, Profile, Chat
}

@Composable
fun ChildDashboardScreen(viewModel: DashboardViewModel) {
    var currentTab by remember { mutableStateOf(DashboardTab.Stats) }
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                HeaderSection(viewModel, currentTab) { tab ->
                    when (tab) {
                        DashboardTab.Risks -> {
                            context.startActivity(Intent(context, MaliciousAppActivity::class.java))
                        }
                        DashboardTab.Location -> {
                            context.startActivity(Intent(context, ChildLocationActivity::class.java))
                        }
                        DashboardTab.Stats -> {
                            currentTab = DashboardTab.Stats
                        }
                        DashboardTab.Profile -> {
                            context.startActivity(Intent(context, AccountSettingsActivity::class.java))
                        }
                        DashboardTab.Chat -> {
                            context.startActivity(Intent(context, ChatActivity::class.java))
                        }
                    }
                }
                
                Crossfade(
                    targetState = currentTab,
                    label = "TabTransition",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) { tab ->
                    when (tab) {
                        DashboardTab.Stats -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 80.dp)
                            ) {
                                item { SafetyScoreCardSection(viewModel) }
                                item { Spacer(modifier = Modifier.height(16.dp)) }
                                item { StatsCard(viewModel) }
                                item { Spacer(modifier = Modifier.height(16.dp)) }
                                item { SleepAnalysisCardSection(viewModel) }
                                item { Spacer(modifier = Modifier.height(16.dp)) }
                                item { AppAnalysisCardSection(viewModel) }
                            }
                        }
                        else -> { 
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }

            // Floating Chat Button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { context.startActivity(Intent(context, ChatActivity::class.java)) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_chat),
                    contentDescription = "Chat",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun HeaderSection(
    viewModel: DashboardViewModel,
    currentTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit
) {
    val letter by viewModel.avatarLetter
    val color by viewModel.avatarColor
    val profileImage by viewModel.profileImageUrl
    val isOffline by viewModel.isOffline
    val isPreview = androidx.compose.ui.platform.LocalInspectionMode.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // User Profile Tab
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (profileImage == null) color else Color.Transparent)
                    .clickable { onTabSelected(DashboardTab.Profile) },
                contentAlignment = Alignment.Center
            ) {
                if (profileImage != null) {
                    AsyncImage(
                        model = profileImage,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        letter,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }

            if (isOffline) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(24.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Offline",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

        Spacer(modifier = Modifier.weight(1f))

        // Action Buttons
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderIconButton(
                iconRes = R.drawable.ic_risk,
                isSelected = currentTab == DashboardTab.Risks
            ) { onTabSelected(DashboardTab.Risks) }

            Spacer(modifier = Modifier.width(12.dp))

            HeaderIconButton(
                iconRes = R.drawable.location,
                isSelected = currentTab == DashboardTab.Location
            ) { onTabSelected(DashboardTab.Location) }

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFD32F2F))
                    .clickable {
                        // SOS Logic - Guarded for Preview
                        if (!isPreview) {
                            val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid
                            if (uid != null) {
                                val alert = mapOf(
                                    "type" to "SOS",
                                    "message" to "SOS! Your child needs help!",
                                    "timestamp" to System.currentTimeMillis(),
                                    "severity" to "Critical"
                                )
                                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                    .collection("alerts").document(uid)
                                    .collection("history").add(alert)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "SOS",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun HeaderIconButton(iconRes: Int, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun SafetyScoreCardSection(viewModel: DashboardViewModel) {
    val score by viewModel.safetyScore
    val status by viewModel.safetyStatus
    val isRisk by viewModel.isHighlyAtRisk

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text("Safety Score", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(80.dp)) {
                    CircularProgressIndicator(
                        progress = { score / 100f },
                        modifier = Modifier.fillMaxSize(),
                        color = if (isRisk) Color.Red else AppGreen,
                        strokeWidth = 8.dp,
                        trackColor = MaterialTheme.colorScheme.background,
                    )
                    Text("$score", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(modifier = Modifier.width(24.dp))
                Column {
                    Text(status, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if (isRisk) Color.Red else AppGreen)
                    Text("Device is ${status.lowercase()}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun StatsCard(viewModel: DashboardViewModel) {
    val screenTime by viewModel.screenTimeToday
    val lastUpdated by viewModel.lastUpdated
    val comparisonText by viewModel.comparisonText
    val hourlyData = viewModel.hourlyUsage
    val appsData = viewModel.topAppsUsage
    val textTertiary = MaterialTheme.colorScheme.onSurfaceVariant
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val isPreview = androidx.compose.ui.platform.LocalInspectionMode.current

    LaunchedEffect(Unit) {
        viewModel.onTabSelected("DAY")
    }

    var selectedHourIndex by remember { mutableIntStateOf(-1) }
    var selectedAppIndex by remember { mutableIntStateOf(-1) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                selectedHourIndex = -1
                selectedAppIndex = -1
            },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Screen time today",
                    color = textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(lastUpdated, color = textTertiary, fontSize = 11.sp)
            }
            
            // Large Time
            Column(modifier = Modifier.padding(top = 15.dp)) {
                Text(
                    text = screenTime, 
                    color = textPrimary, 
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = comparisonText, 
                    color = textTertiary, 
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 3.5.dp)
                )
            }
            
            Spacer(modifier = Modifier.height(17.dp))
            
            // By Hour Chart
            Text("By hour", color = textSecondary, fontSize = 12.sp)
            
            val maxHourlyVal = remember(hourlyData.toList()) {
                val peak = hourlyData.maxOrNull() ?: 0f
                when {
                    peak <= 0f -> 20f
                    peak <= 20f -> 20f
                    peak <= 40f -> 40f
                    else -> 60f
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(139.dp).padding(top = 9.dp)) {
                // Background Grid
                val gridLineColor = MaterialTheme.colorScheme.outlineVariant
                Canvas(modifier = Modifier.fillMaxSize().padding(end = 60.dp, bottom = 20.dp)) {
                    val lineCount = 3
                    val gridHeight = size.height
                    val spacing = gridHeight / (lineCount - 1)
                    for (i in 0 until lineCount) {
                        val y = i * spacing
                        drawLine(
                            color = gridLineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                    }
                }

                // Bars
                Row(
                    modifier = Modifier.fillMaxSize().padding(end = 60.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(24) { i ->
                        val value = hourlyData.getOrNull(i) ?: 0f
                        val isSelected = selectedHourIndex == i
                        val barAlpha by animateFloatAsState(
                            targetValue = if (selectedHourIndex == -1 || isSelected) 1f else 0.2f,
                            animationSpec = tween(durationMillis = 250),
                            label = "barAlpha"
                        )
                        
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (value > 0) {
                                        selectedHourIndex = if (selectedHourIndex == i) -1 else i
                                        selectedAppIndex = -1
                                    } else {
                                        selectedHourIndex = -1
                                        selectedAppIndex = -1
                                    }
                                },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (value > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight((value / maxHourlyVal).coerceIn(0f, 1f))
                                        .background(AppGreen.copy(alpha = barAlpha), shape = RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }

                val density = LocalDensity.current
                var lastSelectedHourIndex by remember { mutableIntStateOf(-1) }
                if (selectedHourIndex != -1) {
                    lastSelectedHourIndex = selectedHourIndex
                }

                val availableWidth = maxWidth - 60.dp
                val tooltipWidth = 105.dp
                
                val targetXAndPointerOffset = remember(lastSelectedHourIndex, availableWidth) {
                    if (lastSelectedHourIndex != -1) {
                        val barWidth = 6.dp
                        val gap = (availableWidth - barWidth * 24) / 23
                        val barCenterX = (barWidth + gap) * lastSelectedHourIndex.toFloat() + barWidth / 2
                        val idealX = barCenterX - tooltipWidth / 2
                        val clampedX = idealX.coerceIn((-27).dp, availableWidth - tooltipWidth + 27.dp)
                        val pOffset = (barCenterX - (clampedX + tooltipWidth / 2)).coerceIn((-26).dp, 26.dp)
                        clampedX to pOffset
                    } else {
                        0.dp to 0.dp
                    }
                }

                val xOffsetAnim by animateIntAsState(
                    targetValue = with(density) { targetXAndPointerOffset.first.toPx().toInt() },
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                    label = "xOffset"
                )
                val pointerOffsetAnim by animateDpAsState(
                    targetValue = targetXAndPointerOffset.second,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                    label = "pointerOffset"
                )
                val yOffsetAnim by animateIntAsState(
                    targetValue = if (lastSelectedHourIndex != -1) {
                        val value = hourlyData.getOrNull(lastSelectedHourIndex) ?: 0f
                        val barTopY = with(density) { (110.dp * (1f - (value / maxHourlyVal).coerceIn(0f, 1f))).toPx() }
                        (barTopY - with(density) { 81.dp.toPx() }).toInt()
                    } else {
                        val firstIdx = hourlyData.indexOfFirst { it > 0 }.coerceAtLeast(0)
                        val value = hourlyData.getOrNull(firstIdx) ?: 0f
                        val barTopY = with(density) { (110.dp * (1f - (value / maxHourlyVal).coerceIn(0f, 1f))).toPx() }
                        (barTopY - with(density) { 81.dp.toPx() }).toInt()
                    },
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                    label = "yOffset"
                )
                
                val tooltipAlpha by animateFloatAsState(
                    targetValue = if (selectedHourIndex != -1) 1f else 0f,
                    animationSpec = tween(durationMillis = 200),
                    label = "tooltipAlpha"
                )

                val isPreview = androidx.compose.ui.platform.LocalInspectionMode.current
                if (tooltipAlpha > 0f && lastSelectedHourIndex != -1) {
                    val value = hourlyData.getOrNull(lastSelectedHourIndex) ?: 0f
                    if (value > 0) {
                        val tooltipText = formatDuration(value)
                        
                        if (isPreview) {
                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = with(density) { xOffsetAnim.toDp() },
                                        y = with(density) { yOffsetAnim.toDp() }
                                    )
                            ) {
                                ChartTooltipContent(tooltipText, pointerOffsetAnim, tooltipAlpha)
                            }
                        } else {
                            ChartTooltip(
                                durationText = tooltipText,
                                xOffset = xOffsetAnim,
                                yOffset = yOffsetAnim,
                                pointerOffset = pointerOffsetAnim,
                                alpha = tooltipAlpha
                            )
                        }
                    }
                }
                
                // X-Axis Labels
                Box(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(end = 60.dp).height(20.dp).offset(y = (-2).dp)
                ) {
                    Text("0:00", color = textTertiary, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomStart))
                    Text("6:00", color = textTertiary, fontSize = 11.sp, modifier = Modifier.align(BiasAlignment(-0.5f, 1f)).offset(x = (-12.5).dp))
                    Text("12:00", color = textTertiary, fontSize = 11.sp, modifier = Modifier.align(BiasAlignment(-0.5f, 1f)).offset(x = 62.5.dp))
                    Text("18:00", color = textTertiary, fontSize = 11.sp, modifier = Modifier.align(BiasAlignment(0.5f, 1f)).offset(x = (2).dp))
                    Text("24:00", color = textTertiary, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomEnd))
                }
                
                // Y-Axis Labels
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).height(110.dp).width(44.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    fun formatVal(v: Float): String {
                        val totalSec = (v * 60).toInt()
                        val h = totalSec / 3600
                        val m = (totalSec % 3600) / 60
                        val s = totalSec % 60
                        
                        return when {
                            h > 0 -> if (m == 0) "${h}h" else "${h}h ${m}m"
                            m > 0 -> if (s == 0) "$m min" else "${m}m ${s}s"
                            else -> "$s sec"
                        }
                    }

                    Text(formatVal(maxHourlyVal), color = textTertiary, fontSize = 11.sp, modifier = Modifier.offset(y = (-6).dp))
                    Text(formatVal(maxHourlyVal / 2f), color = textTertiary, fontSize = 11.sp, modifier = Modifier.offset(y = 0.dp))
                    Text("0 min", color = textTertiary, fontSize = 11.sp, modifier = Modifier.offset(y = 6.dp))
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            
            // By App Chart
            Text("By app", color = textSecondary, fontSize = 12.sp)

            val maxAppVal = remember(appsData.toList()) {
                val peak = appsData.maxOfOrNull { it.minutes } ?: 0f
                if (peak <= 0f) 20f
                else {
                    (((peak + 19.9f) / 20).toInt() * 20).toFloat().coerceAtLeast(20f)
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth().height(158.dp).padding(top = 8.dp)) {
                // Background Grid
                val gridLineColor = MaterialTheme.colorScheme.outlineVariant
                Canvas(modifier = Modifier.fillMaxSize().padding(end = 60.dp, bottom = 40.dp)) {
                    val lineCount = 3
                    val gridHeight = size.height
                    val spacing = gridHeight / (lineCount - 1)
                    for (i in 0 until lineCount) {
                        val y = i * spacing
                        drawLine(
                            color = gridLineColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                    }
                }

                // Bars
                Row(
                    modifier = Modifier.fillMaxSize().padding(end = 60.dp, bottom = 40.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(6) { i ->
                        val appUsage = appsData.getOrNull(i)
                        val isSelected = selectedAppIndex == i
                        val barAlpha by animateFloatAsState(
                            targetValue = if (selectedAppIndex == -1 || isSelected) 1f else 0.2f,
                            animationSpec = tween(durationMillis = 250),
                            label = "appBarAlpha"
                        )

                        Box(
                            modifier = Modifier
                                .width(24.dp)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {
                                    if (appUsage != null && appUsage.minutes > 0) {
                                        selectedAppIndex = if (selectedAppIndex == i) -1 else i
                                        selectedHourIndex = -1
                                    } else {
                                        selectedAppIndex = -1
                                        selectedHourIndex = -1
                                    }
                                },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            appUsage?.let {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight((it.minutes / maxAppVal).coerceIn(0f, 1f))
                                        .background(AppGreen.copy(alpha = barAlpha), shape = RoundedCornerShape(5.dp))
                                )
                            }
                        }
                    }
                }

                // Tooltip
                val densityApp = LocalDensity.current
                var lastSelectedAppIndex by remember { mutableIntStateOf(-1) }
                if (selectedAppIndex != -1) {
                    lastSelectedAppIndex = selectedAppIndex
                }

                val availableWidthApp = maxWidth - 60.dp
                val tooltipWidthApp = 105.dp

                val targetXAndPointerOffsetApp = remember(lastSelectedAppIndex, availableWidthApp) {
                    if (lastSelectedAppIndex != -1) {
                        val barWidth = 24.dp
                        val gap = (availableWidthApp - barWidth * 6) / 5
                        val barCenterX = (barWidth + gap) * lastSelectedAppIndex.toFloat() + barWidth / 2
                        val idealX = barCenterX - tooltipWidthApp / 2
                        val clampedX = idealX.coerceIn((-27).dp, availableWidthApp - tooltipWidthApp + 27.dp)
                        val pOffset = (barCenterX - (clampedX + tooltipWidthApp / 2)).coerceIn((-26).dp, 26.dp)
                        clampedX to pOffset
                    } else {
                        0.dp to 0.dp
                    }
                }

                val xOffsetAnimApp by animateIntAsState(
                    targetValue = with(densityApp) { targetXAndPointerOffsetApp.first.toPx().toInt() },
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                    label = "xOffsetApp"
                )
                val pointerOffsetAnimApp by animateDpAsState(
                    targetValue = targetXAndPointerOffsetApp.second,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                    label = "pointerOffsetApp"
                )
                val yOffsetAnimApp by animateIntAsState(
                    targetValue = if (lastSelectedAppIndex != -1) {
                        val appUsage = appsData.getOrNull(lastSelectedAppIndex)
                        val value = appUsage?.minutes ?: 0f
                        val barTopY = with(densityApp) { (110.dp * (1f - (value / maxAppVal).coerceIn(0f, 1f))).toPx() }
                        (barTopY - with(densityApp) { 81.dp.toPx() }).toInt()
                    } else {
                        val firstIdx = appsData.indexOfFirst { it.minutes > 0 }.coerceAtLeast(0)
                        val appUsage = appsData.getOrNull(firstIdx)
                        val value = appUsage?.minutes ?: 0f
                        val barTopY = with(densityApp) { (110.dp * (1f - (value / maxAppVal).coerceIn(0f, 1f))).toPx() }
                        (barTopY - with(densityApp) { 81.dp.toPx() }).toInt()
                    },
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                    label = "yOffsetApp"
                )
                
                val tooltipAlphaApp by animateFloatAsState(
                    targetValue = if (selectedAppIndex != -1) 1f else 0f,
                    animationSpec = tween(durationMillis = 200),
                    label = "tooltipAlphaApp"
                )

                if (tooltipAlphaApp > 0f && lastSelectedAppIndex != -1) {
                    val appUsage = appsData.getOrNull(lastSelectedAppIndex)
                    if (appUsage != null && appUsage.minutes > 0) {
                        val tooltipText = formatDuration(appUsage.minutes)

                        if (isPreview) {
                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = with(densityApp) { xOffsetAnimApp.toDp() },
                                        y = with(densityApp) { yOffsetAnimApp.toDp() }
                                    )
                            ) {
                                ChartTooltipContent(tooltipText, pointerOffsetAnimApp, tooltipAlphaApp)
                            }
                        } else {
                            ChartTooltip(
                                durationText = tooltipText,
                                xOffset = xOffsetAnimApp,
                                yOffset = yOffsetAnimApp,
                                pointerOffset = pointerOffsetAnimApp,
                                alpha = tooltipAlphaApp
                            )
                        }
                    }
                }

                // App Icons (X-Axis Labels)
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(end = 60.dp).height(38.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(6) { i ->
                        val appUsage = appsData.getOrNull(i)
                        Box(modifier = Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                            if (appUsage?.icon != null) {
                                Surface(
                                    modifier = Modifier.size(24.dp),
                                    shape = RoundedCornerShape(6.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    AsyncImage(
                                        model = appUsage.icon,
                                        contentDescription = null,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(1.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                
                // Y-Axis Labels
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).height(110.dp).width(44.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start
                ) {
                    fun formatVal(v: Float): String {
                        val totalSec = (v * 60).toInt()
                        val h = totalSec / 3600
                        val m = (totalSec % 3600) / 60
                        val s = totalSec % 60
                        
                        return when {
                            h > 0 -> if (m == 0) "${h}h" else "${h}h ${m}m"
                            m > 0 -> if (s == 0) "$m min" else "${m}m ${s}s"
                            else -> "$s sec"
                        }
                    }

                    Text(formatVal(maxAppVal), color = textTertiary, fontSize = 11.sp, modifier = Modifier.offset(y = (-6).dp))
                    Text(formatVal(maxAppVal / 2f), color = textTertiary, fontSize = 11.sp, modifier = Modifier.offset(y = 0.dp))
                    Text("0 min", color = textTertiary, fontSize = 11.sp, modifier = Modifier.offset(y = 6.dp))
                }
            }

            Spacer(modifier = Modifier.height(15.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))
            
            // Footer
            val context = LocalContext.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { 
                        context.startActivity(Intent(context, UsageDetailActivity::class.java))
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("View details", color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = textTertiary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

private fun formatDuration(minutes: Float): String {
    val roundedMin = Math.round(minutes)
    val h = roundedMin / 60
    val m = roundedMin % 60
    
    return when {
        h > 0 -> if (m == 0) "${h}h" else "${h}h ${m}m"
        else -> "$roundedMin min"
    }
}

@Composable
fun AppAnalysisCard(
    appEntries: List<AppAnalysisEntry>,
    totalTime: String,
    totalMs: Long,
    comparison: String,
    selectedFilter: String,
    onFilterChange: (String) -> Unit,
    onViewDetails: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
            // Header: Weekly/Monthly and Last Updated
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedFilter == "WEEK") "This Week" else "This Month",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
            }

            Spacer(modifier = Modifier.height(9.dp))

            // Usage Total and Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = totalTime,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 24.sp
                        )
                    )
                    Text(
                        text = comparison,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    )
                }

                // Custom Toggle (Pill shape)
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .height(32.dp)
                        .width(155.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.background)
                        .padding(4.dp)
                ) {
                    val filters = listOf("WEEK", "MONTH")
                    val selectedIndex = filters.indexOf(selectedFilter).let { if (it == -1) 0 else it }
                    
                    val indicatorOffset by animateDpAsState(
                        targetValue = (selectedIndex * 73.5f).dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "filterOffset"
                    )

                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .fillMaxHeight()
                            .width(73.5.dp)
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
                    )

                    Row(modifier = Modifier.fillMaxSize()) {
                        filters.forEach { filter ->
                            val isSelected = selectedFilter == filter
                            val textColor by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(durationMillis = 200),
                                label = "textColor"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onFilterChange(filter) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = filter,
                                    modifier = if (filter == "MONTH") Modifier.padding(horizontal = 4.dp) else Modifier,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = textColor,
                                        fontSize = 12.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // App List with Bar progress
            val maxMs = appEntries.firstOrNull()?.totalMs ?: 1L
            appEntries.take(6).forEachIndexed { index, entry ->
                key(entry.packageName) {
                    var visible by remember { mutableStateOf(false) }
                    LaunchedEffect(selectedFilter) {
                        visible = false
                        delay(index * 30L)
                        visible = true
                    }

                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(animationSpec = tween(300)) + expandVertically(animationSpec = tween(300)),
                        exit = fadeOut(animationSpec = tween(150)),
                        label = "appRow"
                    ) {
                        AppUsageRow(entry, maxMs, totalMs)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onViewDetails() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "App usage details",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 15.sp
                    )
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun AppUsageRow(entry: AppAnalysisEntry, maxMs: Long, totalMs: Long) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = RoundedCornerShape(10.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface
        ) {
            AsyncImage(
                model = entry.icon,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.appLabel,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            
            val progress = (entry.totalMs.toFloat() / maxMs).coerceIn(0f, 1f)
            val animatedProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
                label = "progressAnim"
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .background(AppGreen, CircleShape)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                val percentage = if (totalMs > 0) (entry.totalMs * 100f / totalMs).toInt() else 0
                Text(
                    text = "$percentage%",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}

@Composable
fun SleepAnalysisCardSection(viewModel: DashboardViewModel) {
    val now = System.currentTimeMillis()
    val calendar = Calendar.getInstance().apply { timeInMillis = now }
    val hour = calendar.get(Calendar.HOUR_OF_DAY)

    val (startTime, endTime) = remember(now, hour) {
        val start = Calendar.getInstance().apply {
            timeInMillis = now
            if (hour < 20) add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 20)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val end = Calendar.getInstance().apply {
            timeInMillis = start
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        Pair(start, end)
    }

    val graphPoints = viewModel.sleepGraphPoints
    val filteredPoints = remember(graphPoints, startTime, endTime) {
        graphPoints.filter { it.timestamp in startTime..endTime }
    }

    val currentStage by viewModel.sleepCurrentStage
    val disturbancesCount = remember(filteredPoints) { filteredPoints.count { it.isDisturbance } }

    val sleepLabel = remember(filteredPoints) {
        val asleepPoints = filteredPoints.count { it.score >= 38f }
        val totalSleepMins = (asleepPoints * 30L) / 60L
        if (totalSleepMins >= 60)
            "${totalSleepMins / 60}h ${totalSleepMins % 60}m"
        else "${totalSleepMins}m"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sleep Analysis", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pulse = rememberInfiniteTransition(label = "livePulse")
                    val dotAlpha by pulse.animateFloat(
                        initialValue = 1f, targetValue = 0.2f,
                        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
                        label = "dotAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AppGreen.copy(alpha = dotAlpha))
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Live", color = AppGreen, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            SleepQualityGraph(
                points = filteredPoints,
                startTime = startTime,
                endTime = endTime,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SleepStatChip(
                    emoji = "\uD83C\uDF19",
                    value = sleepLabel,
                    label = "Slept",
                    modifier = Modifier.weight(1f)
                )
                SleepStatChip(
                    emoji = "⚡",
                    value = "$disturbancesCount",
                    label = "Disturbances",
                    valueColor = if (disturbancesCount > 2) Color(0xFFE53935) else TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                SleepStatChip(
                    emoji = "\uD83D\uDCA4",
                    value = currentStage,
                    label = "Stage",
                    valueColor = when (currentStage) {
                        "Deep Sleep"  -> AppGreen
                        "REM"         -> Color(0xFF7C4DFF)
                        "Light Sleep" -> Color(0xFF0288D1)
                        else          -> TextSecondary
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SleepQualityGraph(
    points: List<SleepGraphPoint>,
    startTime: Long,
    endTime: Long,
    modifier: Modifier = Modifier
) {
    var revealTarget by remember { mutableFloatStateOf(0f) }
    val revealFraction by animateFloatAsState(
        targetValue = revealTarget,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "reveal"
    )
    LaunchedEffect(points.size) { 
        revealTarget = 0f
        delay(50)
        revealTarget = 1f 
    }

    val pulse = rememberInfiniteTransition(label = "dotPulse")
    val dotRadius by pulse.animateFloat(
        initialValue = 5f, targetValue = 11f,
        animationSpec = infiniteRepeatable(tween(1000), RepeatMode.Reverse),
        label = "dotRadius"
    )

    val sdf = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val lineColor    = Color(0xFF2ECC71)
    val fillTop      = Color(0x882ECC71)
    val fillBottom   = Color(0x002ECC71)
    val disturbColor = Color(0x44FF6B6B)
    val gridColor    = MaterialTheme.colorScheme.outlineVariant
    val axisColor    = MaterialTheme.colorScheme.onSurfaceVariant
    val dotColor     = Color(0xFF2ECC71)
    val dotRingColor = Color(0x662ECC71)

    val visibleCount = (points.size * revealFraction).toInt()
    val visible = remember(points, revealFraction) { points.take(visibleCount) }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 20.dp)
                .drawWithCache {
                    val padL = 8f
                    val padR = 0f
                    val padT = 10f
                    val padB = 0f
                    val gW = size.width - padL - padR
                    val gH = size.height - padT - padB

                    val tsRange = (endTime - startTime).toFloat().coerceAtLeast(1f)
                    fun toX(ts: Long) = padL + (ts - startTime) / tsRange * gW
                    fun toY(s: Float) = padT + gH - (s / 100f) * gH

                    val linePath = Path()
                    val fillPath = Path()

                    if (visible.isNotEmpty()) {
                        val xs = visible.map { toX(it.timestamp) }
                        val ys = visible.map { toY(it.score) }

                        linePath.moveTo(xs[0], ys[0])
                        for (i in 0 until xs.size - 1) {
                            val cx = (xs[i] + xs[i + 1]) / 2f
                            linePath.cubicTo(cx, ys[i], cx, ys[i + 1], xs[i + 1], ys[i + 1])
                        }

                        fillPath.addPath(linePath)
                        fillPath.lineTo(xs.last(), padT + gH)
                        fillPath.lineTo(xs.first(), padT + gH)
                        fillPath.close()
                    }

                    onDrawBehind {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        listOf(0f, 50f, 100f).forEach { pct ->
                            val y = toY(pct)
                            drawLine(
                                color = gridColor,
                                start = Offset(padL, y),
                                end = Offset(padL + gW, y),
                                strokeWidth = 1.5f,
                                pathEffect = dash
                            )
                        }

                        visible.forEach { pt ->
                            if (pt.isDisturbance) {
                                val x = toX(pt.timestamp)
                                drawRect(disturbColor, topLeft = Offset(x - 8f, padT), size = Size(16f, gH))
                            }
                        }

                        if (visible.isNotEmpty()) {
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(fillTop, fillBottom),
                                    startY = padT,
                                    endY = padT + gH
                                )
                            )

                            drawPath(
                                path = linePath,
                                color = lineColor,
                                style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )

                            val lx = toX(visible.last().timestamp)
                            val ly = toY(visible.last().score)
                            drawCircle(dotRingColor, dotRadius, Offset(lx, ly))
                            drawCircle(dotColor, 6f, Offset(lx, ly))
                        }
                    }
                }
        ) { }

        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .width(38.dp)
                .fillMaxHeight()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text("100%", fontSize = 9.sp, color = axisColor)
            Text("50%",  fontSize = 9.sp, color = axisColor)
            Text("0%",   fontSize = 9.sp, color = axisColor)
        }

        val tsRange = (endTime - startTime)
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(end = 38.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val labelCount = 4
            repeat(labelCount + 1) { i ->
                val ts = startTime + (tsRange * i.toFloat() / labelCount).toLong()
                Text(
                    text = sdf.format(Date(ts)),
                    fontSize = 9.sp,
                    color = axisColor
                )
            }
        }
        
        if (points.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
                Text("No sleep data for this session", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun SleepStatChip(
    emoji: String,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = valueColor, maxLines = 1)
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AppAnalysisCardSection(viewModel: DashboardViewModel) {
    val context = LocalContext.current
    val analysisFilter by viewModel.analysisFilter
    val totalTime by viewModel.analysisTotalTime
    val totalMs by viewModel.analysisTotalMs
    val comparison by viewModel.analysisComparison

    AppAnalysisCard(
        appEntries      = viewModel.analysisEntries.toList(),
        totalTime       = totalTime,
        totalMs         = totalMs,
        comparison      = comparison,
        selectedFilter  = analysisFilter,
        onFilterChange  = { viewModel.onAnalysisFilterSelected(it) },
        onViewDetails   = {
            context.startActivity(
                Intent(context, UsageDetailActivity::class.java)
            )
        }
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PreviewChildDashboardScreen() {
    val mockViewModel = remember { MockDashboardViewModel() }
    ChildControlTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            ChildDashboardScreen(mockViewModel)
        }
    }
}
