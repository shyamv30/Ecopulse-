package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.MonitoringAnalyticsEngine
import com.example.model.ConsumptionMetrics
import com.example.model.EcoLocation
import com.example.model.LocationCategory
import com.example.model.LocationScope
import com.example.model.ReportStatus
import com.example.model.UserProfile
import com.example.model.UserStatus
import com.example.model.WastageReport
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.ResourceTrendChart
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalEcoColors
import com.example.util.QrAndImageUtils

@Composable
fun AdminDashboardScreen(
    institutionMetrics: ConsumptionMetrics,
    allUsers: List<UserProfile>,
    allLocations: List<EcoLocation>,
    allReports: List<WastageReport>,
    onUpdateReport: (WastageReport, ReportStatus, String?, Long) -> Unit,
    onCreateLocation: (String, LocationCategory, String?, LocationScope) -> Unit,
    onToggleLocationActive: (EcoLocation) -> Unit,
    onDeleteLocation: (String) -> Unit,
    onToggleUserStatus: (UserProfile) -> Unit,
    onGrantAdmin: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val eco = LocalEcoColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingReport by remember { mutableStateOf<WastageReport?>(null) }
    var showCreateLocation by remember { mutableStateOf(false) }
    var qrPreviewLoc by remember { mutableStateOf<EcoLocation?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Analytics") }, icon = { Icon(Icons.Default.Analytics, null) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Reports") }, icon = { Icon(Icons.Default.ReportProblem, null) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Locations") }, icon = { Icon(Icons.Default.LocationOn, null) })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Users") }, icon = { Icon(Icons.Default.People, null) })
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Institution-Wide Analytics",
                            subtitle = "Live aggregate across all registered accounts & locations"
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            KpiMetricCard(
                                title = "Total Water",
                                valueText = if (institutionMetrics.totalWaterLitres > 0) MonitoringAnalyticsEngine.formatQty(institutionMetrics.totalWaterLitres, "L") else "No data",
                                subtitle = "${allUsers.size} registered users",
                                icon = Icons.Default.WaterDrop,
                                accentColor = eco.water,
                                containerColor = eco.waterContainer,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Total Electricity",
                                valueText = if (institutionMetrics.totalElectricityKwh > 0) MonitoringAnalyticsEngine.formatQty(institutionMetrics.totalElectricityKwh, "kWh") else "No data",
                                subtitle = "${allReports.count { it.parsedStatus != ReportStatus.RESOLVED }} open reports",
                                icon = Icons.Default.Bolt,
                                accentColor = eco.electricity,
                                containerColor = eco.electricityContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        ResourceTrendChart(
                            title = "Institution Water Trend",
                            unit = "L",
                            series = institutionMetrics.waterSeries,
                            lineColor = eco.water,
                            fillColor = eco.waterContainer
                        )
                    }
                    item {
                        ResourceTrendChart(
                            title = "Institution Electricity Trend",
                            unit = "kWh",
                            series = institutionMetrics.electricitySeries,
                            lineColor = eco.electricity,
                            fillColor = eco.electricityContainer
                        )
                    }
                }
            }

            1 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Report Management (${allReports.size})",
                            subtitle = "Review submissions, change status, add notes, and award points"
                        )
                    }
                    if (allReports.isEmpty()) {
                        item {
                            EmptyStateCard("No reports submitted", "Wastage reports from users will appear here for review.", Icons.Default.ReportProblem)
                        }
                    } else {
                        items(allReports, key = { it.id }) { rep ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                ReportTrackingCard(rep)
                                OutlinedButton(
                                    onClick = { editingReport = rep },
                                    modifier = Modifier.fillMaxWidth().testTag("admin_review_report_${rep.id}")
                                ) {
                                    Text("Review & Update Status (${rep.reporterName})")
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Location & QR Management",
                            subtitle = "Institutional & user locations",
                            trailing = {
                                Button(onClick = { showCreateLocation = true }) {
                                    Icon(Icons.Default.AddLocationAlt, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add")
                                }
                            }
                        )
                    }
                    if (allLocations.isEmpty()) {
                        item {
                            EmptyStateCard("No locations yet", "Create institutional locations to generate campus QR codes.", Icons.Default.QrCode2)
                        }
                    } else {
                        items(allLocations, key = { it.id }) { loc ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(loc.name, style = MaterialTheme.typography.titleSmall)
                                        Text("${loc.parsedCategory.label} • ${loc.parsedScope.label}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(onClick = { qrPreviewLoc = loc }) { Text("QR") }
                                    Switch(checked = loc.active, onCheckedChange = { onToggleLocationActive(loc) })
                                    IconButton(onClick = { onDeleteLocation(loc.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "User & Activity Management (${allUsers.size})",
                            subtitle = "Manage member statuses and administrator privileges"
                        )
                    }
                    items(allUsers, key = { it.userId }) { u ->
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${u.greenScore} pts", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(
                                    text = "${u.parsedAccountType.label} • ${u.parsedStatus.label} • ${u.conservedActionsCount} actions • ${u.resolvedReportsCount} resolved",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { onToggleUserStatus(u) }) {
                                        Text(if (u.parsedStatus == UserStatus.ACTIVE) "Suspend" else "Activate")
                                    }
                                    OutlinedButton(onClick = { onGrantAdmin(u.userId, u.displayName) }) {
                                        Icon(Icons.Default.AdminPanelSettings, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Make Admin")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingReport != null) {
        val rep = editingReport!!
        var nextStatus by remember(rep) { mutableStateOf(rep.parsedStatus) }
        var comment by remember(rep) { mutableStateOf(rep.adminComment.orEmpty()) }
        var pointsStr by remember(rep) { mutableStateOf(if (rep.rewardPointsAwarded > 0) rep.rewardPointsAwarded.toString() else "50") }

        AlertDialog(
            onDismissRequest = { editingReport = null },
            title = { Text("Review ${rep.reportCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${rep.parsedWastageType.label} at ${rep.locationName}", style = MaterialTheme.typography.titleSmall)
                    Text("Update Status", style = MaterialTheme.typography.labelMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportStatus.entries.forEach { st ->
                            FilterChip(
                                selected = nextStatus == st,
                                onClick = { nextStatus = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { if (it.length <= 400) comment = it },
                        label = { Text("Admin Comment") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (nextStatus == ReportStatus.RESOLVED && rep.rewardPointsAwarded == 0L) {
                        OutlinedTextField(
                            value = pointsStr,
                            onValueChange = { pointsStr = it },
                            label = { Text("Verified Reward Points (0-500)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val pts = pointsStr.trim().toLongOrNull()?.coerceIn(0L, 500L) ?: 50L
                    onUpdateReport(rep, nextStatus, comment.trim().ifBlank { null }, pts)
                    editingReport = null
                }) { Text("Save Update") }
            },
            dismissButton = {
                TextButton(onClick = { editingReport = null }) { Text("Cancel") }
            }
        )
    }

    if (showCreateLocation) {
        CreateLocationDialog(
            isAdmin = true,
            onDismiss = { showCreateLocation = false },
            onCreate = { name, cat, zone, scope ->
                onCreateLocation(name, cat, zone, scope)
                showCreateLocation = false
            }
        )
    }

    if (qrPreviewLoc != null) {
        val loc = qrPreviewLoc!!
        val bmp = remember(loc.qrCodeValue) { QrAndImageUtils.generateQrBitmap(loc.qrCodeValue, 480) }
        AlertDialog(
            onDismissRequest = { qrPreviewLoc = null },
            title = { Text(loc.name) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "QR Code",
                            modifier = Modifier.size(210.dp).clip(MaterialTheme.shapes.medium).background(Color.White).padding(8.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(loc.qrCodeValue, style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { qrPreviewLoc = null }) { Text("Close") }
            }
        )
    }
}
