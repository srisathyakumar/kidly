package com.child.app.child

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PreviewChildDashboardViewModel() {
    val mockViewModel = remember { MockDashboardViewModel() }
    MaterialTheme {
        ChildDashboardScreen(viewModel = mockViewModel)
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewHeaderSection() {
    val mockViewModel = remember { MockDashboardViewModel() }
    HeaderSection(
        viewModel = mockViewModel,
        currentTab = DashboardTab.Stats,
        onTabSelected = {}
    )
}

@Preview(showBackground = true)
@Composable
fun PreviewStatsCard() {
    val mockViewModel = remember { MockDashboardViewModel() }
    StatsCard(viewModel = mockViewModel)
}

@Preview(showBackground = true)
@Composable
fun PreviewAppAnalysisCardSection() {
    val mockViewModel = remember { MockDashboardViewModel() }
    AppAnalysisCardSection(viewModel = mockViewModel)
}
