package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.MonitoringAnalyticsEngine
import com.example.model.ConsumptionMetrics
import com.example.model.ConsumptionRecord
import com.example.model.DateFilterRange
import com.example.model.EcoLocation
import com.example.model.ResourceType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PeriodComparisonBadge
import com.example.ui.components.ResourceTrendChart
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalEcoColors

@Composable
fun MonitorScreen(
    filteredRecords: List<ConsumptionRecord>,
    metrics: ConsumptionMetrics,
    locations: List<EcoLocation>,
    selectedResource: ResourceType?,
    selectedLocationId: String?,
    selectedDateRange: DateFilterRange,
    includeSimulated: Boolean,
    onSelectResource: (ResourceType?) -> Unit,
    onSelectLocationId: (String?) -> Unit,
    onSelectDateRange: (DateFilterRange) -> Unit,
    onToggleIncludeSimulated: (Boolean) -> Unit,
    onEditRecord: (ConsumptionRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val eco = LocalEcoColors.current
    var showLocationMenu by remember { mutableStateOf(false) }

    val availableLocationNames = remember(filteredRecords, locations) {
        val fromLocs = locations.map { it.id to it.name }
        val fromRecs = filteredRecords.map { (it.locationId.ifBlank { it.locationName }) to it.locationName }
        (fromLocs + fromRecs).distinctBy { it.second }
    }
    val selectedLocationLabel = availableLocationNames.firstOrNull { it.first == selectedLocationId }?.second ?: "All Locations"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Automatic Monitoring",
                subtitle = "Live calculations, period comparisons, and recommendations"
            )
        }

        // Filter Bar
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Filter Analysis", style = MaterialTheme.typography.titleSmall)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedResource == null,
                            onClick = { onSelectResource(null) },
                            label = { Text("All Resources") },
                            modifier = Modifier.testTag("filter_res_all")
                        )
                        FilterChip(
                            selected = selectedResource == ResourceType.WATER,
                            onClick = { onSelectResource(ResourceType.WATER) },
                            label = { Text("Water (L)") },
                            modifier = Modifier.testTag("filter_res_water")
                        )
                        FilterChip(
                            selected = selectedResource == ResourceType.ELECTRICITY,
                            onClick = { onSelectResource(ResourceType.ELECTRICITY) },
                            label = { Text("Electricity (kWh)") },
                            modifier = Modifier.testTag("filter_res_electricity")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DateFilterRange.entries.forEach { range ->
                            FilterChip(
                                selected = selectedDateRange == range,
                                onClick = { onSelectDateRange(range) },
                                label = { Text(range.label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            OutlinedButton(
                                onClick = { showLocationMenu = true },
                                modifier = Modifier.testTag("filter_location_btn")
                            ) {
                                Text("Zone: $selectedLocationLabel")
                            }
                            DropdownMenu(
                                expanded = showLocationMenu,
                                onDismissRequest = { showLocationMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Locations") },
                                    onClick = {
                                        onSelectLocationId(null)
                                        showLocationMenu = false
                                    }
                                )
                                availableLocationNames.forEach { (idOrName, name) ->
                                    DropdownMenuItem(
                                        text = { Text(name) },
                                        onClick = {
                                            onSelectLocationId(idOrName)
                                            showLocationMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Include Simulated", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(6.dp))
                            Switch(
                                checked = includeSimulated,
                                onCheckedChange = onToggleIncludeSimulated
                            )
                        }
                    }
                }
            }
        }

        // Totals & Averages
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiMetricCard(
                    title = "Filtered Water",
                    valueText = if (metrics.totalWaterLitres > 0) MonitoringAnalyticsEngine.formatQty(metrics.totalWaterLitres, "L") else "No data",
                    subtitle = "Monthly: ${MonitoringAnalyticsEngine.formatQty(metrics.monthlyWaterLitres, "L")}",
                    icon = Icons.Default.WaterDrop,
                    accentColor = eco.water,
                    containerColor = eco.waterContainer,
                    modifier = Modifier.weight(1f)
                )
                KpiMetricCard(
                    title = "Filtered Electricity",
                    valueText = if (metrics.totalElectricityKwh > 0) MonitoringAnalyticsEngine.formatQty(metrics.totalElectricityKwh, "kWh") else "No data",
                    subtitle = "Monthly: ${MonitoringAnalyticsEngine.formatQty(metrics.monthlyElectricityKwh, "kWh")}",
                    icon = Icons.Default.Bolt,
                    accentColor = eco.electricity,
                    containerColor = eco.electricityContainer,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Comparison summary
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Period-over-Period Comparison", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Water Trend", style = MaterialTheme.typography.bodyMedium)
                        PeriodComparisonBadge(metrics.waterComparisonPct)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Electricity Trend", style = MaterialTheme.typography.bodyMedium)
                        PeriodComparisonBadge(metrics.electricityComparisonPct)
                    }
                }
            }
        }

        if (selectedResource == null || selectedResource == ResourceType.WATER) {
            item {
                ResourceTrendChart(
                    title = "Water Usage Graph",
                    unit = "L",
                    series = metrics.waterSeries,
                    lineColor = eco.water,
                    fillColor = eco.waterContainer
                )
            }
        }

        if (selectedResource == null || selectedResource == ResourceType.ELECTRICITY) {
            item {
                ResourceTrendChart(
                    title = "Electricity Usage Graph",
                    unit = "kWh",
                    series = metrics.electricitySeries,
                    lineColor = eco.electricity,
                    fillColor = eco.electricityContainer
                )
            }
        }

        // Automatic Conservation Recommendations
        if (metrics.recommendations.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Conservation Recommendations", style = MaterialTheme.typography.titleMedium)
                        }
                        metrics.recommendations.forEach { tip ->
                            Text("• $tip", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Filtered Records (${filteredRecords.size})",
                subtitle = "Edit or remove entries; monitoring updates automatically"
            )
        }

        if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No matching consumption data",
                    message = "Adjust your filters or log a consumption record in Add Consumption.",
                    icon = Icons.Default.Analytics
                )
            }
        } else {
            items(filteredRecords, key = { it.id }) { rec ->
                MonitorRecordCard(
                    record = rec,
                    onEdit = { onEditRecord(rec) },
                    onDelete = { onDeleteRecord(rec.id) }
                )
            }
        }
    }
}

@Composable
private fun MonitorRecordCard(
    record: ConsumptionRecord,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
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
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = MonitoringAnalyticsEngine.formatQty(record.quantity, record.unit),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isWater) eco.water else eco.electricity
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = record.parsedPeriod.label,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (record.simulated) {
                        Spacer(Modifier.width(6.dp))
                        Surface(color = eco.warningContainer, shape = MaterialTheme.shapes.small) {
                            Text(
                                text = "Simulated",
                                style = MaterialTheme.typography.labelSmall,
                                color = eco.warning,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${record.locationName} (${record.parsedCategory.label}) • ${MonitoringAnalyticsEngine.formatShortDate(record.recordDateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!record.notes.isNullOrBlank()) {
                    Text(
                        text = record.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!record.simulated) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit record")
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete record", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
