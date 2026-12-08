package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.EcoLocation
import com.example.model.LocationCategory
import com.example.model.LocationScope
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.util.QrAndImageUtils
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun QrScannerScreen(
    locations: List<EcoLocation>,
    isAdmin: Boolean,
    onCreateLocation: (String, LocationCategory, String?, LocationScope, (EcoLocation) -> Unit) -> Unit,
    onDeleteLocation: (String) -> Unit,
    onUseLocationForConsumption: (EcoLocation) -> Unit,
    onUseLocationForReport: (EcoLocation) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var scannedCodeText by remember { mutableStateOf<String?>(null) }
    var matchedLocation by remember { mutableStateOf<EcoLocation?>(null) }
    var manualCodeInput by remember { mutableStateOf("") }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    // Location QR creator dialog state
    var showAddLocationDialog by remember { mutableStateOf(false) }
    var qrPreviewLocation by remember { mutableStateOf<EcoLocation?>(null) }

    fun handleDetectedQr(rawValue: String) {
        scannedCodeText = rawValue
        val cleanId = rawValue.removePrefix("ECOPULSE_LOC:").trim()
        matchedLocation = locations.firstOrNull {
            it.qrCodeValue == rawValue || it.id == cleanId || it.name.equals(cleanId, ignoreCase = true)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Scan QR Code") },
                icon = { Icon(Icons.Default.QrCodeScanner, contentDescription = null) },
                modifier = Modifier.testTag("qr_tab_scan")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Locations & QRs") },
                icon = { Icon(Icons.Default.QrCode2, contentDescription = null) },
                modifier = Modifier.testTag("qr_tab_locations")
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    SectionHeader(
                        title = "QR Location Identification",
                        subtitle = "Point camera at an EcoPulse location QR or select manually below"
                    )
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (hasCameraPermission) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(250.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CameraQrPreview(
                                        onQrDetected = { raw -> handleDetectedQr(raw) },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Surface(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "Align QR code inside frame",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = "Camera permission needed",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "Camera permission is required to scan QR codes directly.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Button(
                                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                        modifier = Modifier.testTag("grant_camera_qr_btn")
                                    ) {
                                        Text("Enable Camera Scanner")
                                    }
                                }
                            }
                        }
                    }
                }

                // Matched Result Card
                if (matchedLocation != null) {
                    val loc = matchedLocation!!
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Location Identified!", style = MaterialTheme.typography.titleMedium)
                                Text("${loc.name} (${loc.parsedCategory.label})", style = MaterialTheme.typography.titleLarge)
                                if (!loc.buildingOrZone.isNullOrBlank()) {
                                    Text("Zone: ${loc.buildingOrZone}", style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { onUseLocationForConsumption(loc) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Log Usage")
                                    }
                                    OutlinedButton(
                                        onClick = { onUseLocationForReport(loc) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Report")
                                    }
                                }
                            }
                        }
                    }
                } else if (!scannedCodeText.isNullOrBlank()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Scanned code '$scannedCodeText' did not match a registered location. Register it in the 'Locations & QRs' tab or select a location below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Manual QR / Location Lookup Fallback
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Manual QR Lookup or Quick Select", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = manualCodeInput,
                                    onValueChange = { manualCodeInput = it },
                                    label = { Text("Enter QR Value or Location Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        if (manualCodeInput.isNotBlank()) handleDetectedQr(manualCodeInput.trim())
                                    }
                                ) { Text("Find") }
                            }

                            if (locations.isNotEmpty()) {
                                Text("Or tap a registered location:", style = MaterialTheme.typography.labelMedium)
                                locations.filter { it.active }.take(6).forEach { loc ->
                                    Surface(
                                        onClick = { matchedLocation = loc },
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("${loc.name} (${loc.parsedCategory.label})", style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Registered Locations & QRs",
                        subtitle = "Generate QR codes for classrooms, labs, washrooms, kitchens, and offices",
                        trailing = {
                            Button(
                                onClick = { showAddLocationDialog = true },
                                modifier = Modifier.testTag("add_location_qr_btn")
                            ) {
                                Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New")
                            }
                        }
                    )
                }

                if (locations.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No locations registered",
                            message = "Tap 'New' to register a location and automatically generate its unique EcoPulse QR code.",
                            icon = Icons.Default.QrCode2
                        )
                    }
                } else {
                    items(locations, key = { it.id }) { loc ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.clickable { qrPreviewLocation = loc }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.QrCode2,
                                    contentDescription = "View QR Code",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(loc.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${loc.parsedCategory.label} • ${loc.parsedScope.label}" +
                                            if (!loc.buildingOrZone.isNullOrBlank()) " • ${loc.buildingOrZone}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { qrPreviewLocation = loc }) {
                                    Text("View QR")
                                }
                                IconButton(onClick = { onDeleteLocation(loc.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete location", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddLocationDialog) {
        CreateLocationDialog(
            isAdmin = isAdmin,
            onDismiss = { showAddLocationDialog = false },
            onCreate = { name, cat, zone, scope ->
                onCreateLocation(name, cat, zone, scope) { created ->
                    showAddLocationDialog = false
                    qrPreviewLocation = created
                }
            }
        )
    }

    if (qrPreviewLocation != null) {
        val loc = qrPreviewLocation!!
        val bmp: Bitmap? = remember(loc.qrCodeValue) {
            QrAndImageUtils.generateQrBitmap(loc.qrCodeValue, 480)
        }
        AlertDialog(
            onDismissRequest = { qrPreviewLocation = null },
            title = { Text(loc.name) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("${loc.parsedCategory.label} • ${loc.parsedScope.label}", style = MaterialTheme.typography.bodySmall)
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "QR Code for ${loc.name}",
                            modifier = Modifier
                                .size(220.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    }
                    Text(loc.qrCodeValue, style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                qrPreviewLocation = null
                                onUseLocationForConsumption(loc)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Log Usage") }
                        OutlinedButton(
                            onClick = {
                                qrPreviewLocation = null
                                onUseLocationForReport(loc)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Report") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { qrPreviewLocation = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraQrPreview(
    onQrDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }
    var lastScanned by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        onDispose {
            scanner.close()
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
            cameraProviderFuture.addListener({
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().apply {
                        surfaceProvider = previewView.surfaceProvider
                    }
                    val imageAnalysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .apply {
                            setAnalyzer(executor) { imageProxy ->
                                val mediaImage = imageProxy.image
                                if (mediaImage != null) {
                                    val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                    scanner.process(image)
                                        .addOnSuccessListener { barcodes ->
                                            val qr = barcodes.firstOrNull { it.format == Barcode.FORMAT_QR_CODE }?.rawValue
                                            if (!qr.isNullOrBlank() && qr != lastScanned) {
                                                lastScanned = qr
                                                onQrDetected(qr)
                                            }
                                        }
                                        .addOnCompleteListener {
                                            imageProxy.close()
                                        }
                                } else {
                                    imageProxy.close()
                                }
                            }
                        }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageAnalysis
                    )
                } catch (_: Exception) {
                    // Camera unavailable on device/emulator
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = modifier
    )
}

@Composable
fun CreateLocationDialog(
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, LocationCategory, String?, LocationScope) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var zone by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(LocationCategory.CLASSROOM) }
    var scope by remember { mutableStateOf(if (isAdmin) LocationScope.INSTITUTIONAL else LocationScope.PERSONAL) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Location & QR") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Location Name *") },
                    placeholder = { Text("e.g. Chemistry Lab 1, Ground Washroom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = zone,
                    onValueChange = { zone = it },
                    label = { Text("Building / Floor / Zone (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LocationCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                if (isAdmin) {
                    Text("Scope", style = MaterialTheme.typography.labelMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        LocationScope.entries.forEachIndexed { idx, s ->
                            SegmentedButton(
                                selected = scope == s,
                                onClick = { scope = s },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = LocationScope.entries.size)
                            ) { Text(s.label) }
                        }
                    }
                }
                if (!error.isNullOrBlank()) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val clean = name.trim()
                if (clean.isEmpty()) {
                    error = "Location name is required."
                } else {
                    onCreate(clean, category, zone.trim().ifBlank { null }, scope)
                }
            }) { Text("Generate QR") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
