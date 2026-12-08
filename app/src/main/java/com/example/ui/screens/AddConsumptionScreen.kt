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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.MonitoringAnalyticsEngine
import com.example.model.ConsumptionRecord
import com.example.model.EcoLocation
import com.example.model.LocationCategory
import com.example.model.PeriodType
import com.example.model.ResourceType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalEcoColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddConsumptionScreen(
    records: List<ConsumptionRecord>,
    locations: List<EcoLocation>,
    scannedLocation: EcoLocation?,
    editingRecord: ConsumptionRecord?,
    onClearScannedLocation: () -> Unit,
    onClearEditing: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onSaveRecord: (
        editingId: String?,
        resourceType: ResourceType,
        locationId: String,
        locationName: String,
        locationCategory: LocationCategory,
        quantity: Double,
        periodType: PeriodType,
        recordDateMillis: Long,
        notes: String?,
        onDone: () -> Unit
    ) -> Unit,
    onStartEditing: (ConsumptionRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val eco = LocalEcoColors.current

    var resourceType by remember { mutableStateOf(ResourceType.WATER) }
    var selectedLocationId by remember { mutableStateOf("") }
    var locationName by remember { mutableStateOf("") }
    var locationCategory by remember { mutableStateOf(LocationCategory.RESIDENTIAL) }
    var quantityText by remember { mutableStateOf("") }
    var periodType by remember { mutableStateOf(PeriodType.DAILY) }
    var recordDateMillis by remember { mutableLongStateOf(MonitoringAnalyticsEngine.startOfDayMillis(System.currentTimeMillis())) }
    var notes by remember { mutableStateOf("") }

    var validationError by remember { mutableStateOf<String?>(null) }
    var savedBannerMessage by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showLocDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(editingRecord) {
        if (editingRecord != null) {
            resourceType = editingRecord.parsedResource
            selectedLocationId = editingRecord.locationId
            locationName = editingRecord.locationName
            locationCategory = editingRecord.parsedCategory
            quantityText = editingRecord.quantity.toString()
            periodType = editingRecord.parsedPeriod
            recordDateMillis = editingRecord.recordDateMillis
            notes = editingRecord.notes.orEmpty()
            validationError = null
        }
    }

    LaunchedEffect(scannedLocation) {
        if (scannedLocation != null) {
            selectedLocationId = scannedLocation.id
            locationName = scannedLocation.name
            locationCategory = scannedLocation.parsedCategory
            onClearScannedLocation()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = if (editingRecord != null) "Edit Consumption Record" else "Add Consumption",
                subtitle = "Enter water (L) or electricity (kWh) usage; dashboards update automatically"
            )
        }

        if (!savedBannerMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = eco.successContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = eco.success)
                        Spacer(Modifier.width(10.dp))
                        Text(savedBannerMessage!!, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    // Resource Type Toggle
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ResourceType.entries.forEachIndexed { idx, res ->
                            SegmentedButton(
                                selected = resourceType == res,
                                onClick = { resourceType = res },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = ResourceType.entries.size),
                                icon = {
                                    Icon(
                                        if (res == ResourceType.WATER) Icons.Default.WaterDrop else Icons.Default.Bolt,
                                        contentDescription = res.label,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("add_res_${res.name.lowercase()}")
                            ) {
                                Text("${res.label} (${res.unit})")
                            }
                        }
                    }

                    // Location picker + QR scan
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (locations.isNotEmpty()) {
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showLocDropdown = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Saved Locations (${locations.size})")
                                }
                                DropdownMenu(
                                    expanded = showLocDropdown,
                                    onDismissRequest = { showLocDropdown = false }
                                ) {
                                    locations.filter { it.active }.forEach { loc ->
                                        DropdownMenuItem(
                                            text = { Text("${loc.name} (${loc.parsedCategory.label})") },
                                            onClick = {
                                                selectedLocationId = loc.id
                                                locationName = loc.name
                                                locationCategory = loc.parsedCategory
                                                showLocDropdown = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenQrScanner,
                            modifier = Modifier.testTag("add_scan_qr_button")
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Location QR", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan QR")
                        }
                    }

                    OutlinedTextField(
                        value = locationName,
                        onValueChange = {
                            locationName = it
                            if (selectedLocationId.isNotBlank()) selectedLocationId = ""
                            validationError = null
                        },
                        label = { Text("Location Name *") },
                        placeholder = { Text("e.g. Lab 204, Main Kitchen, Block A") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("add_location_input")
                    )

                    // Category chips
                    Column {
                        Text("Location Category", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LocationCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = locationCategory == cat,
                                    onClick = { locationCategory = cat },
                                    label = { Text(cat.label) }
                                )
                            }
                        }
                    }

                    // Quantity
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = {
                            quantityText = it
                            validationError = null
                        },
                        label = { Text("Consumption Quantity (${resourceType.unit}) *") },
                        placeholder = { Text(if (resourceType == ResourceType.WATER) "e.g. 145.5" else "e.g. 18.2") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("add_quantity_input")
                    )

                    // Time Period
                    Column {
                        Text("Time Period", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(6.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            PeriodType.entries.forEachIndexed { idx, period ->
                                SegmentedButton(
                                    selected = periodType == period,
                                    onClick = { periodType = period },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = PeriodType.entries.size)
                                ) {
                                    Text(period.label)
                                }
                            }
                        }
                    }

                    // Date selector
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth().testTag("add_date_button")
                    ) {
                        Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Date: ${MonitoringAnalyticsEngine.formatShortDate(recordDateMillis)}")
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { if (it.length <= 300) notes = it },
                        label = { Text("Optional Description / Notes") },
                        placeholder = { Text("e.g. Morning meter reading or equipment cycle") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("add_notes_input")
                    )

                    if (!validationError.isNullOrBlank()) {
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (editingRecord != null) {
                            OutlinedButton(
                                onClick = {
                                    onClearEditing()
                                    locationName = ""
                                    quantityText = ""
                                    notes = ""
                                    selectedLocationId = ""
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel Edit")
                            }
                        }

                        Button(
                            onClick = {
                                val cleanLoc = locationName.trim()
                                val parsedQty = quantityText.trim().toDoubleOrNull()
                                when {
                                    cleanLoc.isEmpty() -> validationError = "Please enter or scan a location name."
                                    cleanLoc.length > 80 -> validationError = "Location name must be 80 characters or less."
                                    parsedQty == null -> validationError = "Please enter a valid numeric quantity."
                                    parsedQty <= 0.0 -> validationError = "Quantity must be greater than zero (negative or zero values are not allowed)."
                                    parsedQty > 10_000_000.0 -> validationError = "Quantity exceeds maximum allowed reading."
                                    else -> {
                                        validationError = null
                                        onSaveRecord(
                                            editingRecord?.id,
                                            resourceType,
                                            selectedLocationId,
                                            cleanLoc,
                                            locationCategory,
                                            parsedQty,
                                            periodType,
                                            recordDateMillis,
                                            notes.trim().ifBlank { null }
                                        ) {
                                            savedBannerMessage = "Saved ${MonitoringAnalyticsEngine.formatQty(parsedQty, resourceType.unit)} for $cleanLoc. Monitoring updated!"
                                            onClearEditing()
                                            quantityText = ""
                                            notes = ""
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("save_consumption_button")
                        ) {
                            Text(if (editingRecord != null) "Update Record" else "Save Consumption")
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Entry History (${records.size})",
                subtitle = "All saved records persist in cloud database"
            )
        }

        if (records.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No consumption entries yet",
                    message = "Your saved water and electricity entries will appear here for editing or review.",
                    icon = Icons.Default.WaterDrop
                )
            }
        } else {
            items(records, key = { it.id }) { rec ->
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
                            Text(
                                text = "${MonitoringAnalyticsEngine.formatQty(rec.quantity, rec.unit)} • ${rec.locationName}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${rec.parsedPeriod.label} • ${MonitoringAnalyticsEngine.formatShortDate(rec.recordDateMillis)}" +
                                    if (rec.simulated) " • Simulated" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!rec.simulated) {
                            IconButton(onClick = { onStartEditing(rec) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit entry")
                            }
                        }
                        IconButton(onClick = { onDeleteRecord(rec.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete entry", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = recordDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let {
                        recordDateMillis = MonitoringAnalyticsEngine.startOfDayMillis(it)
                    }
                    showDatePicker = false
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}
