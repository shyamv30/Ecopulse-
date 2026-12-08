package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.MonitoringAnalyticsEngine
import com.example.model.AnomalyAlert
import com.example.model.ConsumptionMetrics
import com.example.model.ConsumptionRecord
import com.example.model.ResourceType
import com.example.model.UserProfile
import com.example.model.WastageReport
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PeriodComparisonBadge
import com.example.ui.components.ResourceTrendChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.SimulatedDataBanner
import com.example.ui.theme.LocalEcoColors

@Composable
fun HomeDashboardScreen(
    profile: UserProfile?,
    isAdmin: Boolean,
    metrics: ConsumptionMetrics,
    records: List<ConsumptionRecord>,
    reports: List<WastageReport>,
    anomalies: List<AnomalyAlert>,
    simulationEnabled: Boolean,
    onNavigateAddConsumption: () -> Unit,
    onNavigateMonitor: () -> Unit,
    onNavigateDetection: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateQrScanner: () -> Unit,
    onNavigateGreenScore: () -> Unit,
    onNavigateAdmin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val eco = LocalEcoColors.current
    val displayName = profile?.displayName?.ifBlank { "Eco Member" } ?: "Eco Member"
    val greenScore = profile?.greenScore ?: 0L
    val waterValue = if (metrics.hasData && metrics.totalWaterLitres > 0) {
        MonitoringAnalyticsEngine.formatQty(metrics.totalWaterLitres, "L")
    } else "No data available"
    val elecValue = if (metrics.hasData && metrics.totalElectricityKwh > 0) {
        MonitoringAnalyticsEngine.formatQty(metrics.totalElectricityKwh, "kWh")
    } else "No data available"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                                    eco.water
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome back,",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val orgText = profile?.organizationName?.takeIf { it.isNotBlank() }
                                val typeLabel = profile?.parsedAccountType?.label ?: "Individual"
                                Text(
                                    text = if (orgText != null) "$typeLabel • $orgText" else "$typeLabel Account",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .clickable(onClick = onNavigateGreenScore)
                                    .testTag("home_green_score_badge")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.EmojiEvents,
                                            contentDescription = "Green Score",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "$greenScore",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = "Green Score",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickBannerAction(
                                icon = Icons.Default.AddCircleOutline,
                                label = "Log Usage",
                                onClick = onNavigateAddConsumption,
                                modifier = Modifier.weight(1f).testTag("home_quick_add")
                            )
                            QuickBannerAction(
                                icon = Icons.Default.QrCodeScanner,
                                label = "Scan QR",
                                onClick = onNavigateQrScanner,
                                modifier = Modifier.weight(1f).testTag("home_quick_qr")
                            )
                            QuickBannerAction(
                                icon = Icons.Default.ReportProblem,
                                label = "Report",
                                onClick = onNavigateReports,
                                modifier = Modifier.weight(1f).testTag("home_quick_report")
                            )
                        }
                    }
                }
            }
        }

        if (simulationEnabled || metrics.hasSimulatedData) {
            item { SimulatedDataBanner() }
        }

        // Totals Row
        item {
            SectionHeader(
                title = "Consumption Overview",
                subtitle = if (metrics.hasData) "Automatically calculated from your entries" else "No consumption logged yet",
                trailing = {
                    TextButton(onClick = onNavigateMonitor) { Text("Monitor") }
                }
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiMetricCard(
                    title = "Total Water",
                    valueText = waterValue,
                    subtitle = if (metrics.hasData) "Today: ${MonitoringAnalyticsEngine.formatQty(metrics.todayWaterLitres, "L")}" else "No data available",
                    icon = Icons.Default.WaterDrop,
                    accentColor = eco.water,
                    containerColor = eco.waterContainer,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Total Electricity",
                    valueText = elecValue,
                    subtitle = if (metrics.hasData) "Today: ${MonitoringAnalyticsEngine.formatQty(metrics.todayElectricityKwh, "kWh")}" else "No data available",
                    icon = Icons.Default.Bolt,
                    accentColor = eco.electricity,
                    containerColor = eco.electricityContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Weekly, Monthly & Previous Comparison
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Period Breakdown & Comparison", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Water (7d / 30d)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (metrics.hasData) {
                                    "${MonitoringAnalyticsEngine.formatQty(metrics.weeklyWaterLitres, "L")} / ${MonitoringAnalyticsEngine.formatQty(metrics.monthlyWaterLitres, "L")}"
                                } else "No data available",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        PeriodComparisonBadge(metrics.waterComparisonPct)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Electricity (7d / 30d)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (metrics.hasData) {
                                    "${MonitoringAnalyticsEngine.formatQty(metrics.weeklyElectricityKwh, "kWh")} / ${MonitoringAnalyticsEngine.formatQty(metrics.monthlyElectricityKwh, "kWh")}"
                                } else "No data available",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        PeriodComparisonBadge(metrics.electricityComparisonPct)
                    }
                }
            }
        }

        // Water & Electricity Charts
        item {
            ResourceTrendChart(
                title = "Water Consumption Trend",
                unit = "L",
                series = metrics.waterSeries,
                lineColor = eco.water,
                fillColor = eco.waterContainer
            )
        }

        item {
            ResourceTrendChart(
                title = "Electricity Consumption Trend",
                unit = "kWh",
                series = metrics.electricitySeries,
                lineColor = eco.electricity,
                fillColor = eco.electricityContainer
            )
        }

        // Smart Anomaly Detection Summary
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onNavigateDetection)
                    .testTag("home_detection_card"),
                colors = CardDefaults.cardColors(
                    containerColor = if (anomalies.isNotEmpty()) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface
                ),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (anomalies.isNotEmpty()) MaterialTheme.colorScheme.error.copy(alpha = 0.15f)
                                else eco.successContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Anomaly Detection",
                            tint = if (anomalies.isNotEmpty()) MaterialTheme.colorScheme.error else eco.success
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (anomalies.isNotEmpty()) {
                                "${anomalies.size} Unusual Usage Alert(s)"
                            } else {
                                "Smart Detection: Normal"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (anomalies.isNotEmpty()) {
                                anomalies.first().title + " • Tap for corrective actions"
                            } else if (records.size < 3) {
                                "Log at least 3 readings per resource to activate baseline anomaly detection."
                            } else {
                                "No unusual spikes or suspected wastage detected."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isAdmin) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateAdmin)
                        .testTag("home_admin_card"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.AdminPanelSettings,
                            contentDescription = "Admin Dashboard",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Administrator Dashboard", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Manage institution-wide analytics, reports, locations, and users",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Recent Activities
        item {
            SectionHeader(
                title = "Recent Activities",
                subtitle = "Latest consumption records & wastage reports"
            )
        }

        if (records.isEmpty() && reports.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No data available",
                    message = "Tap 'Log Usage' or 'Scan QR' above to record your first water or electricity reading.",
                    icon = Icons.Default.History
                )
            }
        } else {
            items(records.take(4), key = { "rec_${it.id}" }) { record ->
                RecentRecordRow(record)
            }
            items(reports.take(3), key = { "rep_${it.id}" }) { report ->
                RecentReportRow(report, onClick = onNavigateReports)
            }
        }
    }
}

@Composable
private fun QuickBannerAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecentRecordRow(record: ConsumptionRecord) {
    val eco = LocalEcoColors.current
    val isWater = record.parsedResource == ResourceType.WATER
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (isWater) eco.waterContainer else eco.electricityContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isWater) Icons.Default.WaterDrop else Icons.Default.Bolt,
                    contentDescription = record.resourceType,
                    tint = if (isWater) eco.water else eco.electricity,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${record.locationName} (${record.parsedPeriod.label})",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = MonitoringAnalyticsEngine.formatShortDate(record.recordDateMillis) +
                        if (record.simulated) " • Simulated" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = MonitoringAnalyticsEngine.formatQty(record.quantity, record.unit),
                style = MaterialTheme.typography.titleSmall,
                color = if (isWater) eco.water else eco.electricity
            )
        }
    }
}

@Composable
private fun RecentReportRow(report: WastageReport, onClick: () -> Unit) {
    Card(
        modifier = Modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ReportProblem,
                    contentDescription = "Wastage Report",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${report.parsedWastageType.label} • ${report.locationName}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = report.reportCode,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = report.parsedStatus.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
