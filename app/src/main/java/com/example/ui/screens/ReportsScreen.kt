package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AnomalyAlert
import com.example.model.EcoLocation
import com.example.model.LocationCategory
import com.example.model.ReportStatus
import com.example.model.ResourceType
import com.example.model.WastageReport
import com.example.model.WastageType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalEcoColors
import com.example.util.QrAndImageUtils

@Composable
fun ReportsScreen(
    reports: List<WastageReport>,
    locations: List<EcoLocation>,
    scannedLocation: EcoLocation?,
    prefilledAnomaly: AnomalyAlert?,
    onClearScannedLocation: () -> Unit,
    onClearPrefilledAnomaly: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onSubmitReport: (
        wastageType: WastageType,
        resourceType: ResourceType,
        locationId: String,
        locationName: String,
        locationCategory: LocationCategory,
        description: String,
        photoBase64: String?,
        onSubmitted: (String) -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val eco = LocalEcoColors.current

    var wastageType by remember { mutableStateOf(WastageType.WATER_LEAKAGE) }
    var resourceType by remember { mutableStateOf(ResourceType.WATER) }
    var locationId by remember { mutableStateOf("") }
    var locationName by remember { mutableStateOf("") }
    var locationCategory by remember { mutableStateOf(LocationCategory.WASHROOM) }
    var description by remember { mutableStateOf("") }
    var photoBase64 by remember { mutableStateOf<String?>(null) }

    var validationError by remember { mutableStateOf<String?>(null) }
    var submittedCode by remember { mutableStateOf<String?>(null) }
    var showLocDropdown by remember { mutableStateOf(false) }

    // Camera capture URI state
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            photoBase64 = QrAndImageUtils.compressUriToBase64(context, uri)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = QrAndImageUtils.createCameraPhotoUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            validationError = "Camera permission is required to capture a photo. You can still upload from gallery."
        }
    }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoBase64 = QrAndImageUtils.compressUriToBase64(context, uri)
        }
    }

    LaunchedEffect(scannedLocation) {
        if (scannedLocation != null) {
            locationId = scannedLocation.id
            locationName = scannedLocation.name
            locationCategory = scannedLocation.parsedCategory
            onClearScannedLocation()
        }
    }

    LaunchedEffect(prefilledAnomaly) {
        if (prefilledAnomaly != null) {
            resourceType = prefilledAnomaly.resourceType
            wastageType = if (prefilledAnomaly.resourceType == ResourceType.WATER) {
                WastageType.WATER_LEAKAGE
            } else {
                WastageType.ELECTRICITY_WASTAGE
            }
            locationName = prefilledAnomaly.locationName
            description = "Suspected wastage flagged by monitoring: ${prefilledAnomaly.explanation}"
            onClearPrefilledAnomaly()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Wastage Reporting",
                subtitle = "Report leaks, idle lighting, fans, or energy waste with photo evidence"
            )
        }

        if (!submittedCode.isNullOrBlank()) {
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
                        Text(
                            text = "Report submitted! Tracking ID: $submittedCode",
                            style = MaterialTheme.typography.titleSmall
                        )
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Wastage Type", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WastageType.entries.forEach { wType ->
                            FilterChip(
                                selected = wastageType == wType,
                                onClick = {
                                    wastageType = wType
                                    if (wType != WastageType.OTHER) {
                                        resourceType = wType.defaultResource
                                    }
                                },
                                label = { Text(wType.label) }
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ResourceType.entries.forEachIndexed { idx, res ->
                            SegmentedButton(
                                selected = resourceType == res,
                                onClick = { resourceType = res },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = ResourceType.entries.size)
                            ) { Text(res.label) }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (locations.isNotEmpty()) {
                            Column(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { showLocDropdown = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Select Zone")
                                }
                                DropdownMenu(
                                    expanded = showLocDropdown,
                                    onDismissRequest = { showLocDropdown = false }
                                ) {
                                    locations.filter { it.active }.forEach { loc ->
                                        DropdownMenuItem(
                                            text = { Text("${loc.name} (${loc.parsedCategory.label})") },
                                            onClick = {
                                                locationId = loc.id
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
                            modifier = Modifier.testTag("report_scan_qr_button")
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan QR")
                        }
                    }

                    OutlinedTextField(
                        value = locationName,
                        onValueChange = {
                            locationName = it
                            if (locationId.isNotBlank()) locationId = ""
                            validationError = null
                        },
                        label = { Text("Location Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("report_location_input")
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            if (it.length <= 500) description = it
                            validationError = null
                        },
                        label = { Text("Description (min 5 chars) *") },
                        placeholder = { Text("Describe the wastage, fixture, or room details...") },
                        minLines = 3,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("report_desc_input")
                    )

                    // Photo Evidence Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    val uri = QrAndImageUtils.createCameraPhotoUri(context)
                                    pendingCameraUri = uri
                                    takePictureLauncher.launch(uri)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("report_camera_btn")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera")
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("report_gallery_btn")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Gallery")
                        }
                    }

                    val previewBitmap = remember(photoBase64) { QrAndImageUtils.decodeBase64Bitmap(photoBase64) }
                    if (previewBitmap != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Selected wastage photo",
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(MaterialTheme.shapes.small),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Text("Photo attached", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { photoBase64 = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove photo")
                            }
                        }
                    }

                    if (!validationError.isNullOrBlank()) {
                        Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            val cleanLoc = locationName.trim()
                            val cleanDesc = description.trim()
                            when {
                                cleanLoc.isEmpty() -> validationError = "Please enter or scan a location."
                                cleanDesc.length < 5 -> validationError = "Please enter at least 5 characters describing the issue."
                                else -> {
                                    validationError = null
                                    onSubmitReport(
                                        wastageType,
                                        resourceType,
                                        locationId,
                                        cleanLoc,
                                        locationCategory,
                                        cleanDesc,
                                        photoBase64
                                    ) { code ->
                                        submittedCode = code
                                        description = ""
                                        photoBase64 = null
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_report_button")
                    ) {
                        Text("Submit Wastage Report")
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Report Tracking (${reports.size})",
                subtitle = "Live status updates from administrators"
            )
        }

        if (reports.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No wastage reports submitted",
                    message = "Submitted reports receive a unique tracking ID and earn Green Score points once verified and resolved.",
                    icon = Icons.Default.ReportProblem
                )
            }
        } else {
            items(reports, key = { it.id }) { rep ->
                ReportTrackingCard(rep)
            }
        }
    }
}

@Composable
fun ReportTrackingCard(report: WastageReport) {
    val eco = LocalEcoColors.current
    val statusColor = when (report.parsedStatus) {
        ReportStatus.SUBMITTED -> MaterialTheme.colorScheme.primary
        ReportStatus.UNDER_REVIEW -> eco.water
        ReportStatus.IN_PROGRESS -> eco.warning
        ReportStatus.RESOLVED -> eco.success
        ReportStatus.REJECTED -> MaterialTheme.colorScheme.error
    }
    val statusContainer = when (report.parsedStatus) {
        ReportStatus.SUBMITTED -> MaterialTheme.colorScheme.primaryContainer
        ReportStatus.UNDER_REVIEW -> eco.waterContainer
        ReportStatus.IN_PROGRESS -> eco.warningContainer
        ReportStatus.RESOLVED -> eco.successContainer
        ReportStatus.REJECTED -> MaterialTheme.colorScheme.errorContainer
    }
    val photoBmp = remember(report.photoDataBase64) { QrAndImageUtils.decodeBase64Bitmap(report.photoDataBase64) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(report.reportCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Surface(color = statusContainer, shape = RoundedCornerShape(50)) {
                    Text(
                        text = report.parsedStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text("${report.parsedWastageType.label} • ${report.locationName}", style = MaterialTheme.typography.titleMedium)
            Text(report.description, style = MaterialTheme.typography.bodySmall)

            if (photoBmp != null) {
                Image(
                    bitmap = photoBmp.asImageBitmap(),
                    contentDescription = "Report evidence photo",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(MaterialTheme.shapes.small),
                    contentScale = ContentScale.Crop
                )
            }

            if (!report.adminComment.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Admin Note: ${report.adminComment}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (report.rewardPointsAwarded > 0L) {
                Text(
                    text = "+${report.rewardPointsAwarded} Green Score points awarded",
                    style = MaterialTheme.typography.labelMedium,
                    color = eco.success
                )
            }
        }
    }
}
