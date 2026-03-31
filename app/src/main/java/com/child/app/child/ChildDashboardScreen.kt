package com.child.app.child

import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.child.app.R
import com.child.app.ProfileActivity

// Pixel-perfect color palette
val GhostGray = Color(0xFFF2F4F7)
val TextPrimary = Color(0xFF1D1B20)
val TextSecondary = Color(0xFF49454F)
val TextTertiary = Color(0xFF938F99)
val AppGreen = Color(0xFF00C853)
val BarBackground = Color(0xFFF2F4F7)

enum class DashboardTab {
    Stats, Risks, Location, Profile
}

@Composable
fun ChildDashboardScreen(viewModel: ChildDashboardViewModel = viewModel()) {
    var currentTab by remember { mutableStateOf(DashboardTab.Stats) }
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = GhostGray
    ) {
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
                        context.startActivity(Intent(context, ProfileActivity::class.java))
                    }
                }
            }
            
            Crossfade(targetState = currentTab, label = "TabTransition") { tab ->
                when (tab) {
                    DashboardTab.Stats -> {
                        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                            SafetyScoreCardSection(viewModel)
                            Spacer(modifier = Modifier.height(16.dp))
                            StatsCard(viewModel)
                            Spacer(modifier = Modifier.height(16.dp))
                            AppAnalysisCardSection(viewModel)
                            Spacer(modifier = Modifier.height(16.dp))
                            SleepAnalysisCardSection(viewModel)
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                    else -> { /* Risks and Location handled by Activities */ }
                }
            }
        }
    }
}

@Composable
fun HeaderSection(
    viewModel: ChildDashboardViewModel, 
    currentTab: DashboardTab,
    onTabSelected: (DashboardTab) -> Unit
) {
    val name by viewModel.userName
    val letter by viewModel.avatarLetter
    val color by viewModel.avatarColor
    val profileImage by viewModel.profileImageUrl
    val isOffline by viewModel.isOffline
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // User Profile Tab
        Row(
            modifier = Modifier
                .offset(x = 3.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White)
                .padding(4.dp)
                .clickable { onTabSelected(DashboardTab.Profile) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (profileImage == null) color else Color.Transparent),
                contentAlignment = Alignment.Center
            ) {
                if (profileImage != null) {
                    AsyncImage(
                        model = profileImage,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                name,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(end = 16.dp)
            )
        }

        if (isOffline) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = Color(0xFFFFEBEE),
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
                            .background(Color.Red)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "Offline",
                        color = Color(0xFFC62828),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Action Buttons
        Row(
            modifier = Modifier.offset(x = (-3).dp),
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
        }
    }
}

@Composable
fun HeaderIconButton(iconRes: Int, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (isSelected) TextPrimary else Color.White)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (isSelected) Color.White else TextPrimary
        )
    }
}

@Composable
fun StatsCard(viewModel: ChildDashboardViewModel) {
    val screenTime by viewModel.screenTimeToday
    val lastUpdated by viewModel.lastUpdated
    val hourlyData = viewModel.hourlyUsage
    val appsData = viewModel.topAppsUsage
    val selectedTab by viewModel.selectedTab

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Screen time today",
                    color = TextPrimary, 
                    fontSize = 14.sp, 
                    fontWeight = FontWeight.SemiBold
                )
                Text(lastUpdated, color = TextTertiary, fontSize = 12.sp)
            }
            
            // Large Time and Toggle
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = screenTime, 
                        color = TextPrimary, 
                        fontSize = 32.sp, 
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "4 h 35 m less than yesterday", 
                        color = TextTertiary, 
                        fontSize = 13.sp, 
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                
                // Toggle Button
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(GhostGray)
                        .padding(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(17.dp))
                            .background(if (selectedTab == "DAY") Color.White else Color.Transparent)
                            .clickable { viewModel.onTabSelected("DAY") }
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "DAY", 
                            color = if (selectedTab == "DAY") TextPrimary else TextTertiary, 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(17.dp))
                            .background(if (selectedTab == "WEEK") Color.White else Color.Transparent)
                            .clickable { viewModel.onTabSelected("WEEK") }
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "WEEK", 
                            color = if (selectedTab == "WEEK") TextPrimary else TextTertiary, 
                            fontSize = 11.sp, 
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // By Hour Chart
            Text("By hour", color = TextSecondary, fontSize = 13.sp)
            
            Box(modifier = Modifier.fillMaxWidth().height(150.dp).padding(top = 8.dp)) {
                // Background Grid
                Canvas(modifier = Modifier.fillMaxSize().padding(end = 45.dp, bottom = 22.dp)) {
                    val lineCount = 3
                    val spacing = size.height / (lineCount - 1)
                    for (i in 0 until lineCount) {
                        val y = i * spacing
                        drawLine(color = GhostGray, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }

                // Bars
                Row(modifier = Modifier.fillMaxSize().padding(end = 45.dp, bottom = 22.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val maxVal = (hourlyData.maxOrNull() ?: 1f).coerceAtLeast(if (selectedTab == "DAY") 60f else 6f)
                    val barWidth = if (selectedTab == "DAY") 4.5.dp else 12.dp
                    
                    repeat(hourlyData.size) { i ->
                        val value = hourlyData.getOrNull(i) ?: 0f
                        Box(
                            modifier = Modifier
                                .width(barWidth)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(1.dp))
                                .background(BarBackground)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight((value / maxVal).coerceIn(0f, 1f))
                                    .align(Alignment.BottomCenter)
                                    .background(AppGreen)
                            )
                        }
                    }
                }
                
                // X-Axis Labels
                Row(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(end = 45.dp)) {
                    if (selectedTab == "DAY") {
                        Text("0:00", color = TextTertiary, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        Text("6:00", color = TextTertiary, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text("12:00", color = TextTertiary, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text("18:00", color = TextTertiary, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        Text("24:00", color = TextTertiary, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    } else {
                        val days = listOf("M", "T", "W", "T", "F", "S", "S")
                        days.forEach { day ->
                            Text(day, color = TextTertiary, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                        }
                    }
                }
                
                // Y-Axis Labels
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).height(128.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    if (selectedTab == "DAY") {
                        Text("1 h", color = TextTertiary, fontSize = 11.sp)
                        Text("30 min", color = TextTertiary, fontSize = 11.sp)
                        Text("0 min", color = TextTertiary, fontSize = 11.sp)
                    } else {
                        Text("8 h", color = TextTertiary, fontSize = 11.sp)
                        Text("4 h", color = TextTertiary, fontSize = 11.sp)
                        Text("0 h", color = TextTertiary, fontSize = 11.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(36.dp))
            
            // By App Chart
            Text("By app", color = TextSecondary, fontSize = 13.sp)

            Box(modifier = Modifier.fillMaxWidth().height(170.dp).padding(top = 8.dp)) {
                // Background Grid
                Canvas(modifier = Modifier.fillMaxSize().padding(end = 45.dp, bottom = 42.dp)) {
                    val lineCount = 3
                    val spacing = size.height / (lineCount - 1)
                    for (i in 0 until lineCount) {
                        val y = i * spacing
                        drawLine(color = GhostGray, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }

                // Bars
                Row(modifier = Modifier.fillMaxSize().padding(end = 45.dp, bottom = 42.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val maxAppVal = (appsData.maxOfOrNull { it.minutes } ?: 1f).coerceAtLeast(120f)
                    repeat(6) { i ->
                        val appUsage = appsData.getOrNull(i)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxHeight()) {
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .weight(1f)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(BarBackground)
                            ) {
                                appUsage?.let {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight((it.minutes / maxAppVal).coerceIn(0f, 1f))
                                            .align(Alignment.BottomCenter)
                                            .background(AppGreen)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            // App Icon
                            appUsage?.icon?.let { icon ->
                                Image(
                                    bitmap = icon.toBitmap().asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } ?: Box(modifier = Modifier.size(24.dp))
                        }
                    }
                }
                
                // Y-Axis Labels
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).height(128.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text("2 h", color = TextTertiary, fontSize = 11.sp)
                    Text("1 h", color = TextTertiary, fontSize = 11.sp)
                    Text("0 min", color = TextTertiary, fontSize = 11.sp)
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = GhostGray, thickness = 1.dp)
            Spacer(modifier = Modifier.height(12.dp))
            
            // Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { /* Details Navigation */ },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("View details", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

// ─── AppAnalysisCardSection ──────────────────────────────────────────────────
// Bridges ViewModel state → AppAnalysisCard composable

@Composable
fun AppAnalysisCardSection(viewModel: ChildDashboardViewModel) {
    val context = LocalContext.current
    val analysisFilter by viewModel.analysisFilter
    val categoryUsageMap by viewModel.categoryUsageMap

    AppAnalysisCard(
        appEntries      = viewModel.analysisEntries.toList(),
        categoryUsage   = categoryUsageMap,
        selectedFilter  = analysisFilter,
        onFilterChange  = { viewModel.onAnalysisFilterSelected(it) },
        onViewDetails   = {
            context.startActivity(
                Intent(context, UsageDetailActivity::class.java)
            )
        }
    )
}
