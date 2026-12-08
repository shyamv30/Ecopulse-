package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.EcoPulseRepository
import com.example.data.PreferencesStore
import com.example.domain.MonitoringAnalyticsEngine
import com.example.model.AccountType
import com.example.model.AnomalyAlert
import com.example.model.AppNotification
import com.example.model.BadgeItem
import com.example.model.ConservationChallenge
import com.example.model.ConsumptionMetrics
import com.example.model.ConsumptionRecord
import com.example.model.DateFilterRange
import com.example.model.EcoLocation
import com.example.model.LeaderboardEntry
import com.example.model.LocationCategory
import com.example.model.LocationScope
import com.example.model.NotificationType
import com.example.model.PeriodType
import com.example.model.ReportStatus
import com.example.model.ResourceType
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserStatus
import com.example.model.WastageReport
import com.example.model.WastageType
import com.example.util.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class EcoPulseViewModel(
    private val repository: EcoPulseRepository,
    private val preferencesStore: PreferencesStore,
    private val notificationHelper: NotificationHelper,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String
) : ViewModel() {

    private companion object {
        const val TAG = "EcoPulseVM"
        const val STOP_TIMEOUT = 5000L
    }

    private fun <T> Flow<T>.toUiState(label: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error ($label)", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT),
                initialValue = UiState.Loading
            )

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    val isAdmin: StateFlow<Boolean> = repository.observeIsAdmin(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("profile")

    val consumptionsState: StateFlow<UiState<List<ConsumptionRecord>>> =
        repository.observeConsumptions(currentUserId).toUiState("consumption records")

    val locationsState: StateFlow<UiState<List<EcoLocation>>> = isAdmin
        .flatMapLatest { admin -> repository.observeLocations(currentUserId, admin) }
        .toUiState("locations")

    val myReportsState: StateFlow<UiState<List<WastageReport>>> =
        repository.observeMyReports(currentUserId).toUiState("wastage reports")

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard(currentUserId).toUiState("leaderboard")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("notifications")

    // Admin-only streams (gated on isAdmin so non-admins never run privileged queries)
    val adminReportsState: StateFlow<UiState<List<WastageReport>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllReportsForAdmin(currentUserId) else flowOf(emptyList())
        }
        .toUiState("admin reports")

    val adminUsersState: StateFlow<UiState<List<UserProfile>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeAllUsersForAdmin(currentUserId) else flowOf(emptyList())
        }
        .toUiState("admin users")

    val adminConsumptionsState: StateFlow<UiState<List<ConsumptionRecord>>> = isAdmin
        .flatMapLatest { admin ->
            if (admin) repository.observeInstitutionConsumptionsForAdmin(currentUserId) else flowOf(emptyList())
        }
        .toUiState("institution consumptions")

    // Preferences
    val darkModeOverride: StateFlow<Boolean?> = preferencesStore.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    val simulationModeEnabled: StateFlow<Boolean> = preferencesStore.simulationModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), false)

    val remindersEnabled: StateFlow<Boolean> = preferencesStore.remindersEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), true)

    // Monitoring Filters
    private val _filterResource = MutableStateFlow<ResourceType?>(null)
    val filterResource: StateFlow<ResourceType?> = _filterResource.asStateFlow()

    private val _filterLocationId = MutableStateFlow<String?>(null)
    val filterLocationId: StateFlow<String?> = _filterLocationId.asStateFlow()

    private val _filterDateRange = MutableStateFlow(DateFilterRange.ALL)
    val filterDateRange: StateFlow<DateFilterRange> = _filterDateRange.asStateFlow()

    private val _includeSimulated = MutableStateFlow(true)
    val includeSimulated: StateFlow<Boolean> = _includeSimulated.asStateFlow()

    // Pre-selected location from QR scanner for Add Consumption or Report
    private val _scannedLocation = MutableStateFlow<EcoLocation?>(null)
    val scannedLocation: StateFlow<EcoLocation?> = _scannedLocation.asStateFlow()

    val filteredConsumptions: StateFlow<List<ConsumptionRecord>> = combine(
        consumptionsState,
        _filterResource,
        _filterLocationId,
        _filterDateRange,
        _includeSimulated
    ) { state, res, locId, range, includeSim ->
        val list = (state as? UiState.Success)?.data ?: emptyList()
        MonitoringAnalyticsEngine.filterRecords(list, res, locId, range, includeSim)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val dashboardMetrics: StateFlow<ConsumptionMetrics> = consumptionsState
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            MonitoringAnalyticsEngine.computeMetrics(list)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ConsumptionMetrics())

    val filteredMetrics: StateFlow<ConsumptionMetrics> = filteredConsumptions
        .map { list -> MonitoringAnalyticsEngine.computeMetrics(list) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ConsumptionMetrics())

    val detectedAnomalies: StateFlow<List<AnomalyAlert>> = consumptionsState
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            MonitoringAnalyticsEngine.detectAnomalies(list)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val badges: StateFlow<List<BadgeItem>> = combine(profileState, dashboardMetrics) { pState, metrics ->
        val profile = (pState as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)
        MonitoringAnalyticsEngine.evaluateBadges(profile, metrics)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val challenges: StateFlow<List<ConservationChallenge>> = combine(profileState, dashboardMetrics) { pState, metrics ->
        val profile = (pState as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)
        MonitoringAnalyticsEngine.evaluateMonthlyChallenges(profile, metrics)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val institutionMetrics: StateFlow<ConsumptionMetrics> = adminConsumptionsState
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            MonitoringAnalyticsEngine.computeMetrics(list)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), ConsumptionMetrics())

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                userId = currentUserId,
                email = userEmail,
                displayName = userDisplayName
            )
        }
    }

    fun setFilterResource(resource: ResourceType?) { _filterResource.value = resource }
    fun setFilterLocationId(locationId: String?) { _filterLocationId.value = locationId }
    fun setFilterDateRange(range: DateFilterRange) { _filterDateRange.value = range }
    fun setIncludeSimulated(include: Boolean) { _includeSimulated.value = include }
    fun setScannedLocation(location: EcoLocation?) { _scannedLocation.value = location }

    fun setDarkMode(darkOverride: Boolean?) {
        viewModelScope.launch { preferencesStore.setDarkMode(darkOverride) }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setRemindersEnabled(enabled) }
    }

    fun sendConsumptionReminderNow() {
        viewModelScope.launch {
            val title = "Daily Conservation Check-In"
            val msg = "Log today's water and electricity readings to keep EcoPulse anomaly detection accurate."
            repository.createNotification(currentUserId, NotificationType.REMINDER, title, msg)
            notificationHelper.showNotification(1001, title, msg)
            _toastEvents.tryEmit("Reminder logged in Notifications")
        }
    }

    fun toggleSimulationMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setSimulationMode(enabled)
            if (enabled) {
                val locs = (locationsState.value as? UiState.Success)?.data ?: emptyList()
                val res = repository.seedSimulationRecords(currentUserId, locs)
                if (res.isSuccess) {
                    _toastEvents.tryEmit("Simulation Mode enabled: tagged sample entries added")
                } else {
                    _toastEvents.tryEmit("Failed to add simulation data: ${res.exceptionOrNull()?.localizedMessage}")
                }
            } else {
                val records = (consumptionsState.value as? UiState.Success)?.data ?: emptyList()
                val res = repository.clearSimulatedRecords(currentUserId, records)
                if (res.isSuccess) {
                    _toastEvents.tryEmit("Simulation Mode off: simulated entries cleared")
                }
            }
        }
    }

    fun updateProfile(displayName: String, accountType: AccountType, organizationName: String?) {
        viewModelScope.launch {
            val res = repository.updateUserProfile(currentUserId, displayName, accountType, organizationName)
            if (res.isSuccess) {
                _toastEvents.tryEmit("Profile updated")
            } else {
                _toastEvents.tryEmit("Could not update profile: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun saveConsumptionRecord(
        editingRecordId: String?,
        resourceType: ResourceType,
        locationId: String,
        locationName: String,
        locationCategory: LocationCategory,
        quantity: Double,
        periodType: PeriodType,
        recordDateMillis: Long,
        notes: String?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val existingRecords = (consumptionsState.value as? UiState.Success)?.data ?: emptyList()
            val result: Result<Any> = if (editingRecordId.isNullOrBlank()) {
                repository.addConsumptionRecord(
                    userId = currentUserId,
                    resourceType = resourceType,
                    locationId = locationId,
                    locationName = locationName,
                    locationCategory = locationCategory,
                    quantity = quantity,
                    periodType = periodType,
                    recordDateMillis = recordDateMillis,
                    notes = notes,
                    simulated = false
                )
            } else {
                repository.updateConsumptionRecord(
                    userId = currentUserId,
                    recordId = editingRecordId,
                    resourceType = resourceType,
                    locationId = locationId,
                    locationName = locationName,
                    locationCategory = locationCategory,
                    quantity = quantity,
                    periodType = periodType,
                    recordDateMillis = recordDateMillis,
                    notes = notes
                )
            }

            if (result.isSuccess) {
                _toastEvents.tryEmit(if (editingRecordId == null) "Consumption record saved!" else "Consumption record updated!")
                evaluatePostSaveMonitoring(
                    previousRecords = existingRecords,
                    newResource = resourceType,
                    newLocId = locationId,
                    newLocName = locationName,
                    newLocCat = locationCategory,
                    newQty = quantity,
                    newPeriod = periodType,
                    newDateMillis = recordDateMillis
                )
                onDone()
            } else {
                _toastEvents.tryEmit("Save failed: ${result.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    private suspend fun evaluatePostSaveMonitoring(
        previousRecords: List<ConsumptionRecord>,
        newResource: ResourceType,
        newLocId: String,
        newLocName: String,
        newLocCat: LocationCategory,
        newQty: Double,
        newPeriod: PeriodType,
        newDateMillis: Long
    ) {
        val simulatedList = previousRecords + ConsumptionRecord(
            id = "temp_${System.currentTimeMillis()}",
            userId = currentUserId,
            resourceType = newResource.name,
            locationId = newLocId,
            locationName = newLocName,
            locationCategory = newLocCat.name,
            quantity = newQty,
            unit = newResource.unit,
            periodType = newPeriod.name,
            recordDateMillis = newDateMillis,
            simulated = false
        )

        // 1. Check anomaly detection
        val anomalies = MonitoringAnalyticsEngine.detectAnomalies(simulatedList)
        val latestAlert = anomalies.firstOrNull { it.detectedDateMillis == newDateMillis && it.resourceType == newResource }
        if (latestAlert != null) {
            val nType = if (newResource == ResourceType.WATER) NotificationType.ANOMALY_WATER else NotificationType.ANOMALY_ELECTRICITY
            repository.createNotification(currentUserId, nType, latestAlert.title, "${latestAlert.explanation} (${latestAlert.disclaimer})")
            notificationHelper.showNotification(newDateMillis.toInt(), latestAlert.title, latestAlert.explanation)
        }

        // 2. Check verified conservation reduction on REAL (non-simulated) data
        val realSameResource = previousRecords.filter { !it.simulated && it.parsedResource == newResource && it.parsedPeriod == newPeriod }
        if (realSameResource.size >= 2) {
            val baseline = realSameResource.map { it.quantity }.average()
            if (baseline > 0.0 && newQty <= baseline * 0.90) {
                val badgeId = if (newResource == ResourceType.WATER) "badge_water_guardian" else "badge_energy_sentinel"
                val cutPct = (((baseline - newQty) / baseline) * 100.0).toInt()
                repository.awardVerifiedConservation(
                    userId = currentUserId,
                    points = 30L,
                    newBadgeIds = listOf(badgeId),
                    milestoneTitle = "+30 Green Score: Verified ${newResource.label} Reduction!",
                    milestoneMessage = "Your $newLocName reading dropped $cutPct% below your ${newResource.label.lowercase()} baseline."
                )
                notificationHelper.showNotification(
                    2002,
                    "+30 Green Score Earned!",
                    "Verified $cutPct% ${newResource.label.lowercase()} reduction at $newLocName."
                )
            }
        }
    }

    fun deleteConsumptionRecord(recordId: String) {
        viewModelScope.launch {
            val res = repository.deleteConsumptionRecord(currentUserId, recordId)
            if (res.isSuccess) _toastEvents.tryEmit("Record deleted")
            else _toastEvents.tryEmit("Delete failed: ${res.exceptionOrNull()?.localizedMessage}")
        }
    }

    fun createLocation(name: String, category: LocationCategory, buildingOrZone: String?, scope: LocationScope, onCreated: (EcoLocation) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.createLocation(currentUserId, name, category, buildingOrZone, scope, isAdmin.value)
            if (res.isSuccess) {
                val created = res.getOrThrow()
                _toastEvents.tryEmit("Location '${created.name}' registered with QR code")
                onCreated(created)
            } else {
                _toastEvents.tryEmit("Failed to register location: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun toggleLocationActive(location: EcoLocation) {
        viewModelScope.launch {
            repository.toggleLocationActive(location.id, !location.active)
        }
    }

    fun deleteLocation(locationId: String) {
        viewModelScope.launch {
            val res = repository.deleteLocation(locationId)
            if (res.isSuccess) _toastEvents.tryEmit("Location removed")
        }
    }

    fun submitWastageReport(
        wastageType: WastageType,
        resourceType: ResourceType,
        locationId: String,
        locationName: String,
        locationCategory: LocationCategory,
        description: String,
        photoBase64: String?,
        onSubmitted: (String) -> Unit
    ) {
        viewModelScope.launch {
            val name = (profileState.value as? UiState.Success)?.data?.displayName ?: userDisplayName
            val res = repository.submitWastageReport(
                userId = currentUserId,
                reporterName = name,
                wastageType = wastageType,
                resourceType = resourceType,
                locationId = locationId,
                locationName = locationName,
                locationCategory = locationCategory,
                description = description,
                photoDataBase64 = photoBase64
            )
            if (res.isSuccess) {
                val code = res.getOrThrow()
                _toastEvents.tryEmit("Report $code submitted!")
                onSubmitted(code)
            } else {
                _toastEvents.tryEmit("Submit failed: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun updateReportByAdmin(report: WastageReport, status: ReportStatus, comment: String?, awardPoints: Long) {
        viewModelScope.launch {
            val res = repository.updateReportByAdmin(report, status, comment, awardPoints)
            if (res.isSuccess) {
                _toastEvents.tryEmit("Report ${report.reportCode} updated to ${status.label}")
            } else {
                _toastEvents.tryEmit("Update failed: ${res.exceptionOrNull()?.localizedMessage}")
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { repository.markNotificationRead(currentUserId, notificationId) }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch { repository.deleteNotification(currentUserId, notificationId) }
    }

    fun toggleUserStatusByAdmin(user: UserProfile) {
        viewModelScope.launch {
            val next = if (user.parsedStatus == UserStatus.ACTIVE) UserStatus.SUSPENDED else UserStatus.ACTIVE
            val res = repository.setUserStatusByAdmin(user.userId, next)
            if (res.isSuccess) _toastEvents.tryEmit("${user.displayName} is now ${next.label}")
        }
    }

    fun grantAdminRole(targetUserId: String, displayName: String) {
        viewModelScope.launch {
            val res = repository.grantAdminRole(targetUserId)
            if (res.isSuccess) _toastEvents.tryEmit("$displayName granted Administrator access")
        }
    }
}
