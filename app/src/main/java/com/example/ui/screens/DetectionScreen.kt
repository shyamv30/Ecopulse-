package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.MonitoringAnalyticsEngine
import com.example.model.AlertSeverity
import com.example.model.AnomalyAlert
import com.example.model.ResourceType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalEcoColors

@Composable
fun DetectionScreen(
    totalRecordsCount: Int,
    anomalies: List<AnomalyAlert>,
    onReportSuspectedWastage: (AnomalyAlert) -> Unit,
    modifier: Modifier = Modifier
) {
    val eco = LocalEcoColors.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Smart Anomaly Detection",
                subtitle = "Software-based statistical analysis of your historical consumption"
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "How detection works",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "EcoPulse compares each new entry against your prior historical average and variance. " +
                            "Alerts require at least 3 records of the same resource & period and are labeled as suspected wastage—never confirmed physical pipe leaks or meter faults.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (totalRecordsCount < 3) {
            item {
                EmptyStateCard(
                    title = "Insufficient Historical Data",
                    message = "You currently have $totalRecordsCount record(s). Log at least 3 water or electricity entries so EcoPulse can establish a reliable baseline without false alarms.",
                    icon = Icons.Default.Shield
                )
            }
        } else if (anomalies.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "All Patterns Within Normal Baseline",
                    message = "Analyzed $totalRecordsCount historical records. No sudden spikes or sustained upward wastage trends detected.",
                    icon = Icons.Default.CheckCircle
                )
            }
        } else {
            items(anomalies, key = { it.id }) { alert ->
                val isWater = alert.resourceType == ResourceType.WATER
                val sevColor = when (alert.severity) {
                    AlertSeverity.HIGH -> MaterialTheme.colorScheme.error
                    AlertSeverity.MEDIUM -> eco.warning
                    AlertSeverity.LOW -> MaterialTheme.colorScheme.primary
                }
                val sevContainer = when (alert.severity) {
                    AlertSeverity.HIGH -> MaterialTheme.colorScheme.errorContainer
                    AlertSeverity.MEDIUM -> eco.warningContainer
                    AlertSeverity.LOW -> MaterialTheme.colorScheme.primaryContainer
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = if (isWater) Icons.Default.WaterDrop else Icons.Default.Bolt,
                                    contentDescription = alert.resourceType.label,
                                    tint = if (isWater) eco.water else eco.electricity,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(alert.title, style = MaterialTheme.typography.titleMedium)
                            }
                            Surface(color = sevContainer, shape = RoundedCornerShape(50)) {
                                Text(
                                    text = alert.severity.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = sevColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Suspected wastage disclaimer pill
                        Surface(
                            color = eco.warningContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = eco.warning, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = alert.disclaimer + if (alert.simulated) " (Simulated Data)" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Why this alert was generated", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text(alert.explanation, style = MaterialTheme.typography.bodySmall)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Suggested Corrective Actions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(alert.correctiveAction, style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = { onReportSuspectedWastage(alert) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().testTag("alert_report_btn_${alert.id}")
                        ) {
                            Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Report Suspected Wastage")
                        }
                    }
                }
            }
        }
    }
}
