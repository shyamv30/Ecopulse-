package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AuthHelper
import com.example.data.EcoPulseRepository
import com.example.data.PreferencesStore
import com.example.model.AnomalyAlert
import com.example.model.ConsumptionRecord
import com.example.model.UiState
import com.example.ui.screens.AddConsumptionScreen
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DetectionScreen
import com.example.ui.screens.GreenScoreScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.EcoPulseTheme
import com.example.util.NotificationHelper
import com.example.viewmodel.EcoPulseViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class EcoRoute(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    MONITOR("Monitor", Icons.Default.Analytics),
    ADD_CONSUMPTION("Add Consumption", Icons.Default.AddCircle),
    DETECTION("Detection", Icons.Default.Shield),
    REPORTS("Reports", Icons.Default.ReportProblem),
    QR_SCANNER("QR Scanner", Icons.Default.QrCodeScanner),
    GREEN_SCORE("Green Score", Icons.Default.EmojiEvents),
    PROFILE("Profile", Icons.Default.Person),
    NOTIFICATIONS("Notifications", Icons.Default.Notifications),
    ADMIN("Admin", Icons.Default.AdminPanelSettings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember { PreferencesStore(context) }
            val darkOverride by prefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = null)

            EcoPulseTheme(
                darkTheme = darkOverride ?: androidx.compose.foundation.isSystemInDarkTheme()
            ) {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        AuthHelper.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            val viewModel: EcoPulseViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        EcoPulseViewModel(
                            repository = EcoPulseRepository(db),
                            preferencesStore = PreferencesStore(app),
                            notificationHelper = NotificationHelper(app),
                            currentUserId = user.uid,
                            userEmail = user.email.orEmpty(),
                            userDisplayName = user.displayName.orEmpty()
                        )
                    }
                }
            )
            EcoPulseMainShell(
                viewModel = viewModel,
                onSignOut = {
                    AuthHelper.signOut(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EcoPulseMainShell(
    viewModel: EcoPulseViewModel,
    onSignOut: () -> Unit
) {
    var currentRoute by remember { mutableStateOf(EcoRoute.HOME) }
    var editingRecord by remember { mutableStateOf<ConsumptionRecord?>(null) }
    var prefilledAnomaly by remember { mutableStateOf<AnomalyAlert?>(null) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val consumptionsState by viewModel.consumptionsState.collectAsStateWithLifecycle()
    val locationsState by viewModel.locationsState.collectAsStateWithLifecycle()
    val myReportsState by viewModel.myReportsState.collectAsStateWithLifecycle()
    val leaderboardState by viewModel.leaderboardState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()

    val adminReportsState by viewModel.adminReportsState.collectAsStateWithLifecycle()
    val adminUsersState by viewModel.adminUsersState.collectAsStateWithLifecycle()

    val dashboardMetrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val filteredConsumptions by viewModel.filteredConsumptions.collectAsStateWithLifecycle()
    val filteredMetrics by viewModel.filteredMetrics.collectAsStateWithLifecycle()
    val detectedAnomalies by viewModel.detectedAnomalies.collectAsStateWithLifecycle()
    val badges by viewModel.badges.collectAsStateWithLifecycle()
    val challenges by viewModel.challenges.collectAsStateWithLifecycle()
    val institutionMetrics by viewModel.institutionMetrics.collectAsStateWithLifecycle()

    val filterResource by viewModel.filterResource.collectAsStateWithLifecycle()
    val filterLocationId by viewModel.filterLocationId.collectAsStateWithLifecycle()
    val filterDateRange by viewModel.filterDateRange.collectAsStateWithLifecycle()
    val includeSimulated by viewModel.includeSimulated.collectAsStateWithLifecycle()
    val scannedLocation by viewModel.scannedLocation.collectAsStateWithLifecycle()

    val darkModeOverride by viewModel.darkModeOverride.collectAsStateWithLifecycle()
    val simulationModeEnabled by viewModel.simulationModeEnabled.collectAsStateWithLifecycle()
    val remindersEnabled by viewModel.remindersEnabled.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val records = (consumptionsState as? UiState.Success)?.data ?: emptyList()
    val locations = (locationsState as? UiState.Success)?.data ?: emptyList()
    val myReports = (myReportsState as? UiState.Success)?.data ?: emptyList()
    val leaderboard = (leaderboardState as? UiState.Success)?.data ?: emptyList()
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadCount = notifications.count { !it.read }

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // BackHandler returns from any secondary route back to HOME
    BackHandler(enabled = currentRoute != EcoRoute.HOME) {
        currentRoute = EcoRoute.HOME
    }

    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 720
    val bottomNavRoutes = listOf(
        EcoRoute.HOME,
        EcoRoute.MONITOR,
        EcoRoute.ADD_CONSUMPTION,
        EcoRoute.REPORTS,
        EcoRoute.PROFILE
    )
    val allMenuRoutes = buildList {
        add(EcoRoute.HOME)
        add(EcoRoute.MONITOR)
        add(EcoRoute.ADD_CONSUMPTION)
        add(EcoRoute.DETECTION)
        add(EcoRoute.REPORTS)
        add(EcoRoute.QR_SCANNER)
        add(EcoRoute.GREEN_SCORE)
        add(EcoRoute.PROFILE)
        add(EcoRoute.NOTIFICATIONS)
        if (isAdmin) add(EcoRoute.ADMIN)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Eco, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("EcoPulse", style = MaterialTheme.typography.titleLarge)
                }
                HorizontalDivider()
                allMenuRoutes.forEach { route ->
                    NavigationDrawerItem(
                        label = { Text(route.title) },
                        selected = currentRoute == route,
                        onClick = {
                            currentRoute = route
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(route.icon, contentDescription = route.title) },
                        badge = if (route == EcoRoute.NOTIFICATIONS && unreadCount > 0) {
                            { Badge { Text("$unreadCount") } }
                        } else if (route == EcoRoute.DETECTION && detectedAnomalies.isNotEmpty()) {
                            { Badge { Text("${detectedAnomalies.size}") } }
                        } else null,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = { Text(currentRoute.title) },
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("nav_drawer_button")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { currentRoute = EcoRoute.QR_SCANNER },
                            modifier = Modifier.testTag("topbar_qr_button")
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Location QR")
                        }
                        IconButton(
                            onClick = { currentRoute = EcoRoute.NOTIFICATIONS },
                            modifier = Modifier.testTag("topbar_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge { Text("$unreadCount") }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!isExpandedScreen) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        bottomNavRoutes.forEach { route ->
                            NavigationBarItem(
                                selected = currentRoute == route,
                                onClick = { currentRoute = route },
                                icon = { Icon(route.icon, contentDescription = route.title) },
                                label = {
                                    Text(
                                        text = if (route == EcoRoute.ADD_CONSUMPTION) "Add" else route.title,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag("bottom_nav_${route.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpandedScreen) {
                    NavigationRail {
                        allMenuRoutes.take(8).forEach { route ->
                            NavigationRailItem(
                                selected = currentRoute == route,
                                onClick = { currentRoute = route },
                                icon = { Icon(route.icon, contentDescription = route.title) },
                                label = { Text(route.title, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxSize()) {
                        when (currentRoute) {
                            EcoRoute.HOME -> HomeDashboardScreen(
                                profile = profile,
                                isAdmin = isAdmin,
                                metrics = dashboardMetrics,
                                records = records,
                                reports = myReports,
                                anomalies = detectedAnomalies,
                                simulationEnabled = simulationModeEnabled,
                                onNavigateAddConsumption = { currentRoute = EcoRoute.ADD_CONSUMPTION },
                                onNavigateMonitor = { currentRoute = EcoRoute.MONITOR },
                                onNavigateDetection = { currentRoute = EcoRoute.DETECTION },
                                onNavigateReports = { currentRoute = EcoRoute.REPORTS },
                                onNavigateQrScanner = { currentRoute = EcoRoute.QR_SCANNER },
                                onNavigateGreenScore = { currentRoute = EcoRoute.GREEN_SCORE },
                                onNavigateAdmin = { currentRoute = EcoRoute.ADMIN }
                            )

                            EcoRoute.MONITOR -> MonitorScreen(
                                filteredRecords = filteredConsumptions,
                                metrics = filteredMetrics,
                                locations = locations,
                                selectedResource = filterResource,
                                selectedLocationId = filterLocationId,
                                selectedDateRange = filterDateRange,
                                includeSimulated = includeSimulated,
                                onSelectResource = viewModel::setFilterResource,
                                onSelectLocationId = viewModel::setFilterLocationId,
                                onSelectDateRange = viewModel::setFilterDateRange,
                                onToggleIncludeSimulated = viewModel::setIncludeSimulated,
                                onEditRecord = { rec ->
                                    editingRecord = rec
                                    currentRoute = EcoRoute.ADD_CONSUMPTION
                                },
                                onDeleteRecord = viewModel::deleteConsumptionRecord
                            )

                            EcoRoute.ADD_CONSUMPTION -> AddConsumptionScreen(
                                records = records,
                                locations = locations,
                                scannedLocation = scannedLocation,
                                editingRecord = editingRecord,
                                onClearScannedLocation = { viewModel.setScannedLocation(null) },
                                onClearEditing = { editingRecord = null },
                                onOpenQrScanner = { currentRoute = EcoRoute.QR_SCANNER },
                                onSaveRecord = viewModel::saveConsumptionRecord,
                                onStartEditing = { editingRecord = it },
                                onDeleteRecord = viewModel::deleteConsumptionRecord
                            )

                            EcoRoute.DETECTION -> DetectionScreen(
                                totalRecordsCount = records.size,
                                anomalies = detectedAnomalies,
                                onReportSuspectedWastage = { alert ->
                                    prefilledAnomaly = alert
                                    currentRoute = EcoRoute.REPORTS
                                }
                            )

                            EcoRoute.REPORTS -> ReportsScreen(
                                reports = myReports,
                                locations = locations,
                                scannedLocation = scannedLocation,
                                prefilledAnomaly = prefilledAnomaly,
                                onClearScannedLocation = { viewModel.setScannedLocation(null) },
                                onClearPrefilledAnomaly = { prefilledAnomaly = null },
                                onOpenQrScanner = { currentRoute = EcoRoute.QR_SCANNER },
                                onSubmitReport = viewModel::submitWastageReport
                            )

                            EcoRoute.QR_SCANNER -> QrScannerScreen(
                                locations = locations,
                                isAdmin = isAdmin,
                                onCreateLocation = { name, cat, zone, scopeLoc, onCreated ->
                                    viewModel.createLocation(name, cat, zone, scopeLoc, onCreated)
                                },
                                onDeleteLocation = viewModel::deleteLocation,
                                onUseLocationForConsumption = { loc ->
                                    viewModel.setScannedLocation(loc)
                                    currentRoute = EcoRoute.ADD_CONSUMPTION
                                },
                                onUseLocationForReport = { loc ->
                                    viewModel.setScannedLocation(loc)
                                    currentRoute = EcoRoute.REPORTS
                                }
                            )

                            EcoRoute.GREEN_SCORE -> GreenScoreScreen(
                                profile = profile,
                                currentUserId = viewModel.currentUserId,
                                badges = badges,
                                challenges = challenges,
                                leaderboard = leaderboard
                            )

                            EcoRoute.PROFILE -> ProfileScreen(
                                profile = profile,
                                userEmail = viewModel.userEmail,
                                isAdmin = isAdmin,
                                darkModeOverride = darkModeOverride,
                                simulationModeEnabled = simulationModeEnabled,
                                remindersEnabled = remindersEnabled,
                                unreadNotificationsCount = unreadCount,
                                onUpdateProfile = viewModel::updateProfile,
                                onSetDarkMode = viewModel::setDarkMode,
                                onToggleSimulationMode = viewModel::toggleSimulationMode,
                                onToggleReminders = viewModel::setRemindersEnabled,
                                onTriggerReminder = viewModel::sendConsumptionReminderNow,
                                onOpenNotifications = { currentRoute = EcoRoute.NOTIFICATIONS },
                                onOpenAdminDashboard = { currentRoute = EcoRoute.ADMIN },
                                onSignOut = onSignOut
                            )

                            EcoRoute.NOTIFICATIONS -> NotificationsScreen(
                                notifications = notifications,
                                onMarkRead = viewModel::markNotificationRead,
                                onDelete = viewModel::deleteNotification
                            )

                            EcoRoute.ADMIN -> AdminDashboardScreen(
                                institutionMetrics = institutionMetrics,
                                allUsers = (adminUsersState as? UiState.Success)?.data ?: emptyList(),
                                allLocations = locations,
                                allReports = (adminReportsState as? UiState.Success)?.data ?: emptyList(),
                                onUpdateReport = viewModel::updateReportByAdmin,
                                onCreateLocation = { name, cat, zone, scopeLoc ->
                                    viewModel.createLocation(name, cat, zone, scopeLoc)
                                },
                                onToggleLocationActive = viewModel::toggleLocationActive,
                                onDeleteLocation = viewModel::deleteLocation,
                                onToggleUserStatus = viewModel::toggleUserStatusByAdmin,
                                onGrantAdmin = viewModel::grantAdminRole
                            )
                        }
                    }
                }
            }
        }
    }
}
