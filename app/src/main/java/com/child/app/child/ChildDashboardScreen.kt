package com.child.app.child

import android.content.Intent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.*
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
fun ChildDashboardScreen(
    viewModel: ChildDashboardViewModel = viewModel(),
    onNavigateToStats: () -> Unit = {},
    onNavigateToLocation: () -> Unit = {},
    onNavigateToChat: () -> Unit = {}
) {
    var currentTab by remember { mutableStateOf(DashboardTab.Stats) }
    val context = LocalContext.current

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = GhostGray
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // ── Main scrollable content ──────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                HeaderSection(viewModel, currentTab) { tab ->
                    when (tab) {
                        DashboardTab.Stats -> {
                            currentTab = DashboardTab.Stats
                        }
                        DashboardTab.Risks -> {
                            context.startActivity(Intent(context, MaliciousAppActivity::class.java))
                        }
                        DashboardTab.Location -> {
                            onNavigateToLocation()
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
                                // Extra bottom space so FAB doesn't overlap last card
                                Spacer(modifier = Modifier.height(96.dp))
                            }
                        }
                        else -> { /* Risks and Location handled by Activities */ }
                    }
                }
            }

            // ── Floating Chat Button ─────────────────────────────────────
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 28.dp)
                    .navigationBarsPadding()
            ) {
                FloatingActionButton(
                    onClick = onNavigateToChat,
                    modifier = Modifier.size(62.dp),
                    shape = CircleShape,
                    containerColor = Color.Black,
                    contentColor = Color.White,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 6.dp,
                        pressedElevation = 10.dp
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Chat,
                        contentDescription = "Chat with Safety Assistant",
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SOSButton(onSOSClick: () -> Unit) {
    Button(
        onClick = onSOSClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(56.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
        shape = RoundedCornerShape(28.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White)
        Spacer(modifier = Modifier.width(12.dp))
        Text("SEND SOS ALERT", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 28.dp, top = 24.dp, bottom = 24.dp), // Increased vertical padding
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(modifier = Modifier.width(6.dp))
        // User Profile Tab
        Row(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.Transparent)
                .clickable { onTabSelected(DashboardTab.Profile) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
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
                    Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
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

            // SOS Button in Header
            Box(
                modifier = Modifier
                    .size(width = 60.dp, height = 40.dp) // Reduced from 69x48
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFFD32F2F))
                    .clickable { viewModel.sendSOS() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "SOS",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
fun HeaderIconButton(iconRes: Int, isSelected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp) // Reduced from 48dp
            .clip(CircleShape)
            .background(if (isSelected) TextPrimary else Color.White)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = null,
            modifier = Modifier.size(20.dp), // Reduced from 24dp
            tint = if (isSelected) Color.White else TextPrimary
        )
    }
}

@Composable
fun StatsCard(viewModel: ChildDashboardViewModel) {
    val context = LocalContext.current
    val screenTime by viewModel.screenTimeToday
    val comparison by viewModel.screenTimeComparison
    val lastUpdated by viewModel.lastUpdated
    val hourlyData = viewModel.hourlyUsage
    val appsData = viewModel.topAppsUsage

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today usage",
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(lastUpdated, color = TextTertiary, fontSize = 12.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Time + Comparison
            Column {
                Text(
                    text = screenTime,
                    color = TextPrimary,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Medium
                )
                
                // Detailed comparison text: e.g. "↓ 22% (3 h 48 m) less than yesterday"
                // The ViewModel currently provides "$diffStr more/less than yesterday"
                // We'll use the simplified version for now or we'd need to update ViewModel
                Text(
                    text = comparison,
                    color = TextTertiary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // By Hour Chart
            Text("By hour", color = TextSecondary, fontSize = 13.sp)

            Box(modifier = Modifier.fillMaxWidth().height(150.dp).padding(top = 12.dp)) {
                // Background Grid
                Canvas(modifier = Modifier.fillMaxSize().padding(end = 48.dp, bottom = 24.dp)) {
                    val lineCount = 3
                    val spacing = size.height / (lineCount - 1)
                    for (i in 0 until lineCount) {
                        val y = i * spacing
                        drawLine(color = GhostGray, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }

                // Bars
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 48.dp, bottom = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val maxVal = (hourlyData.maxOrNull() ?: 1f).coerceAtLeast(40f)
                    repeat(24) { i ->
                        val value = hourlyData.getOrNull(i) ?: 0f
                        Box(
                            modifier = Modifier
                                .width(6.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(BarBackground)
                        ) {
                            if (value > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight((value / maxVal).coerceIn(0.1f, 1f))
                                        .align(Alignment.BottomCenter)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(AppGreen)
                                )
                            }
                        }
                    }
                }

                // X-Axis Labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(end = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("0:00", color = TextTertiary, fontSize = 9.sp)
                    Text("6:00", color = TextTertiary, fontSize = 9.sp)
                    Text("12:00", color = TextTertiary, fontSize = 9.sp)
                    Text("18:00", color = TextTertiary, fontSize = 9.sp)
                    Text("24:00", color = TextTertiary, fontSize = 9.sp)
                }

                // Y-Axis Labels
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).fillMaxHeight().padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text("1h", color = TextTertiary, fontSize = 11.sp)
                    Text("30 min", color = TextTertiary, fontSize = 11.sp)
                    Text("0 min", color = TextTertiary, fontSize = 11.sp)
                }
            }

            Spacer(modifier = Modifier.height(36.dp))

            // By App Chart
            Text("By app", color = TextSecondary, fontSize = 13.sp)

            Box(modifier = Modifier.fillMaxWidth().height(180.dp).padding(top = 12.dp)) {
                // Background Grid
                Canvas(modifier = Modifier.fillMaxSize().padding(end = 48.dp, bottom = 52.dp)) {
                    val lineCount = 3
                    val spacing = size.height / (lineCount - 1)
                    for (i in 0 until lineCount) {
                        val y = i * spacing
                        drawLine(color = GhostGray, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }

                // Bars
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(end = 48.dp, bottom = 52.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val maxAppVal = (appsData.maxOfOrNull { it.minutes } ?: 1f).coerceAtLeast(60f)
                    repeat(6) { i ->
                        val appUsage = appsData.getOrNull(i)
                        Box(
                            modifier = Modifier
                                .width(34.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(6.dp))
                                .background(BarBackground)
                        ) {
                            appUsage?.let {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight((it.minutes / maxAppVal).coerceIn(0.1f, 1f))
                                        .align(Alignment.BottomCenter)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(AppGreen)
                                )
                            }
                        }
                    }
                }
                
                // App Icons below bars
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(end = 48.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    repeat(6) { i ->
                        val appUsage = appsData.getOrNull(i)
                        Box(modifier = Modifier.width(34.dp), contentAlignment = Alignment.Center) {
                            appUsage?.icon?.let { icon ->
                                Image(
                                    bitmap = icon.toBitmap().asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } ?: Spacer(modifier = Modifier.size(24.dp))
                        }
                    }
                }

                // Y-Axis Labels
                Column(
                    modifier = Modifier.align(Alignment.TopEnd).fillMaxHeight().padding(bottom = 52.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text("1 h", color = TextTertiary, fontSize = 11.sp)
                    Text("30 min", color = TextTertiary, fontSize = 11.sp)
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
                    .clickable { 
                        context.startActivity(Intent(context, UsageDetailActivity::class.java))
                    },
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

@Composable
fun HistoricalUsageCard(dateText: String, timeText: String, subtitle: String, lastUpdated: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(dateText, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(lastUpdated, color = TextTertiary, fontSize = 12.sp)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(timeText, color = TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.Medium)
                    Text(subtitle, color = TextTertiary, fontSize = 13.sp)
                }
                
                // Toggle Button (Static for history usually)
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(19.dp))
                        .background(GhostGray)
                        .padding(2.dp)
                ) {
                    listOf("DAY", "WEEK", "MONTH").forEach { tab ->
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(17.dp))
                                .background(if (tab == "DAY") Color.White else Color.Transparent)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(tab, color = if (tab == "DAY") TextPrimary else TextTertiary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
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
