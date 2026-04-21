package com.child.app.child

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.child.app.ui.theme.ChildControlTheme
import com.child.app.viewmodel.AppRisk
import com.child.app.viewmodel.MaliciousAppViewModel

class MaliciousAppActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChildControlTheme {
                MaliciousAppScreen(onBack = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaliciousAppScreen(
    onBack: () -> Unit,
    viewModel: MaliciousAppViewModel = viewModel()
) {
    val uiState = viewModel.uiState
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()

    val backgroundColor = if (isDark) Color(0xFF010F01) else Color(0xFFF9FFF9)
    val contentColor = if (isDark) Color.White else Color.Black
    val greenAccent = Color(0xFF00BD35)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    if (uiState.scanComplete) {
                        Text("Viruses & risks", fontWeight = FontWeight.Normal, color = contentColor)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack, 
                            contentDescription = "Back", 
                            tint = contentColor
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { /* TODO: Show menu */ }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = contentColor)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = backgroundColor)
            )
        },
        containerColor = backgroundColor,
        bottomBar = {
            Box(modifier = Modifier.padding(16.dp).navigationBarsPadding()) {
                Button(
                    onClick = { viewModel.startScan(context) },
                    enabled = !uiState.isScanning,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.scanComplete) Color(0xFF4285F4) else greenAccent,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        if (uiState.isScanning) "Scanning..." else if (uiState.scanComplete) "Scan Again" else "scan",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!uiState.scanComplete) {
                // Initial / Scanning State (Images 1 & 2)
                Spacer(modifier = Modifier.weight(1f))
                
                CircularScoreView(
                    score = if (uiState.isScanning) uiState.progress else 84,
                    isScanning = uiState.isScanning,
                    isDark = isDark
                )

                Spacer(modifier = Modifier.height(48.dp))

                Text(
                    text = if (uiState.isScanning) "Scanning: ${uiState.currentAppName}" else "system is in good condition.",
                    color = contentColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Normal,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                
                Spacer(modifier = Modifier.weight(1.5f))
            } else {
                // Post-Scan State (Images 3-6)
                Spacer(modifier = Modifier.height(16.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (uiState.risksFound.isEmpty()) "Secure" else "Risks Found",
                            color = if (uiState.risksFound.isEmpty()) greenAccent else Color.Red,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (uiState.risksFound.isEmpty()) "is monitoring suspicious activity." else "Immediate action required",
                            color = contentColor.copy(alpha = 0.6f),
                            fontSize = 14.sp
                        )
                    }
                    
                    // Thunderbolt Circle
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(greenAccent.copy(alpha = 0.4f), Color.Transparent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = greenAccent,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                Icons.Default.Bolt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(12.dp).fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))

                Text(
                    "Scan records",
                    modifier = Modifier.align(Alignment.Start),
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) Color(0xFF1A1C1A) else Color(0xFFF1F3F1)
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        if (uiState.risksFound.isEmpty()) {
                            item {
                                ScanRecordItem(
                                    title = "Installation scan",
                                    summary = "Scanned all apps. No risks found.",
                                    time = "00:00:24",
                                    isDark = isDark
                                )
                            }
                        } else {
                            items(uiState.risksFound) { risk ->
                                ScanRecordItem(
                                    title = risk.appName,
                                    summary = risk.status,
                                    time = "Just now",
                                    isDark = isDark,
                                    isRisk = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CircularScoreView(score: Int, isScanning: Boolean, isDark: Boolean) {
    val greenAccent = Color(0xFF00BD35)
    val innerCircleColor = if (isDark) Color(0xFFE8F5E9).copy(alpha = 0.1f) else Color(0xFFE8F5E9)
    val textColor = if (isDark) Color.White else Color.Black

    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(240.dp)) {
        // Outer Progress Track
        Canvas(modifier = Modifier.size(220.dp)) {
            drawCircle(
                color = if (isDark) Color(0xFF1B2E1B) else Color(0xFFE0E0E0),
                style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = greenAccent,
                startAngle = -90f,
                sweepAngle = (score / 100f) * 360f,
                useCenter = false,
                style = Stroke(width = 24.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        // Inner Circle
        Surface(
            modifier = Modifier.size(160.dp),
            shape = CircleShape,
            color = innerCircleColor
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "$score",
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Medium,
                    color = textColor
                )
                Text(
                    text = "pts",
                    fontSize = 18.sp,
                    color = textColor.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
fun ScanRecordItem(title: String, summary: String, time: String, isDark: Boolean, isRisk: Boolean = false) {
    val contentColor = if (isDark) Color.White else Color.Black
    
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            color = contentColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = summary,
            color = if (isRisk) Color.Red else contentColor.copy(alpha = 0.6f),
            fontSize = 14.sp
        )
        Text(
            text = time,
            color = contentColor.copy(alpha = 0.4f),
            fontSize = 12.sp
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = if (isDark) Color(0xFF2E312E) else Color(0xFFE0E2E0))
    }
}
