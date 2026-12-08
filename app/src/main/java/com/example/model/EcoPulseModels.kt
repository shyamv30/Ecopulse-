package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AccountType(val label: String) {
    INDIVIDUAL("Individual"),
    INSTITUTIONAL("Institutional")
}

enum class UserStatus(val label: String) {
    ACTIVE("Active"),
    SUSPENDED("Suspended")
}

enum class ResourceType(val label: String, val unit: String) {
    WATER("Water", "L"),
    ELECTRICITY("Electricity", "kWh")
}

enum class PeriodType(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

enum class LocationCategory(val label: String) {
    CLASSROOM("Classroom"),
    LABORATORY("Laboratory"),
    WASHROOM("Washroom"),
    KITCHEN("Kitchen"),
    OFFICE("Office"),
    RESIDENTIAL("Residential"),
    OTHER("Other")
}

enum class LocationScope(val label: String) {
    PERSONAL("Personal"),
    INSTITUTIONAL("Institutional")
}

enum class WastageType(val label: String, val defaultResource: ResourceType) {
    WATER_LEAKAGE("Water Leakage", ResourceType.WATER),
    ELECTRICITY_WASTAGE("Electricity Wastage", ResourceType.ELECTRICITY),
    UNNECESSARY_LIGHTING("Unnecessary Lighting", ResourceType.ELECTRICITY),
    UNNECESSARY_FAN("Unnecessary Fan Usage", ResourceType.ELECTRICITY),
    OTHER("Other Wastage", ResourceType.WATER)
}

enum class ReportStatus(val label: String) {
    SUBMITTED("Submitted"),
    UNDER_REVIEW("Under Review"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
    REJECTED("Rejected")
}

enum class NotificationType(val label: String) {
    ANOMALY_WATER("Water Alert"),
    ANOMALY_ELECTRICITY("Electricity Alert"),
    SUSPECTED_WASTAGE("Suspected Wastage"),
    REMINDER("Reminder"),
    REPORT_STATUS("Report Update"),
    ACHIEVEMENT("Achievement")
}

inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val accountType: String = AccountType.INDIVIDUAL.name,
    val organizationName: String? = null,
    val status: String = UserStatus.ACTIVE.name,
    val greenScore: Long = 0L,
    val conservedActionsCount: Long = 0L,
    val resolvedReportsCount: Long = 0L,
    val badges: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedAccountType: AccountType get() = enumOrDefault(accountType, AccountType.INDIVIDUAL)
    val parsedStatus: UserStatus get() = enumOrDefault(status, UserStatus.ACTIVE)

    fun toCreateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to userId,
            "email" to email,
            "displayName" to displayName.take(80),
            "accountType" to accountType,
            "organizationName" to organizationName?.takeIf { it.isNotBlank() }?.take(120),
            "status" to UserStatus.ACTIVE.name,
            "greenScore" to 0L,
            "conservedActionsCount" to 0L,
            "resolvedReportsCount" to 0L,
            "badges" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val accountType: String = AccountType.INDIVIDUAL.name,
    val organizationName: String? = null,
    val greenScore: Long = 0L,
    val badgeCount: Long = 0L,
    val conservedActionsCount: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedAccountType: AccountType get() = enumOrDefault(accountType, AccountType.INDIVIDUAL)
}

@Keep
@IgnoreExtraProperties
data class EcoLocation(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val category: String = LocationCategory.OTHER.name,
    val buildingOrZone: String? = null,
    val qrCodeValue: String = "",
    val scope: String = LocationScope.PERSONAL.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: LocationCategory get() = enumOrDefault(category, LocationCategory.OTHER)
    val parsedScope: LocationScope get() = enumOrDefault(scope, LocationScope.PERSONAL)
}

@Keep
@IgnoreExtraProperties
data class ConsumptionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val resourceType: String = ResourceType.WATER.name,
    val locationId: String = "",
    val locationName: String = "",
    val locationCategory: String = LocationCategory.OTHER.name,
    val quantity: Double = 0.0,
    val unit: String = "L",
    val periodType: String = PeriodType.DAILY.name,
    val recordDateMillis: Long = 0L,
    val notes: String? = null,
    val simulated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedResource: ResourceType get() = enumOrDefault(resourceType, ResourceType.WATER)
    val parsedPeriod: PeriodType get() = enumOrDefault(periodType, PeriodType.DAILY)
    val parsedCategory: LocationCategory get() = enumOrDefault(locationCategory, LocationCategory.OTHER)
}

@Keep
@IgnoreExtraProperties
data class WastageReport(
    @DocumentId val id: String = "",
    val reportCode: String = "",
    val userId: String = "",
    val reporterName: String = "",
    val wastageType: String = WastageType.WATER_LEAKAGE.name,
    val resourceType: String = ResourceType.WATER.name,
    val locationId: String = "",
    val locationName: String = "",
    val locationCategory: String = LocationCategory.OTHER.name,
    val description: String = "",
    val photoDataBase64: String? = null,
    val status: String = ReportStatus.SUBMITTED.name,
    val adminComment: String? = null,
    val rewardPointsAwarded: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedWastageType: WastageType get() = enumOrDefault(wastageType, WastageType.OTHER)
    val parsedResource: ResourceType get() = enumOrDefault(resourceType, ResourceType.WATER)
    val parsedStatus: ReportStatus get() = enumOrDefault(status, ReportStatus.SUBMITTED)
    val parsedCategory: LocationCategory get() = enumOrDefault(locationCategory, LocationCategory.OTHER)
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = NotificationType.REMINDER.name,
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    val referenceId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: NotificationType get() = enumOrDefault(type, NotificationType.REMINDER)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ChartDataPoint(
    val label: String,
    val value: Double,
    val dateMillis: Long,
    val simulated: Boolean
)

data class ConsumptionMetrics(
    val hasData: Boolean = false,
    val hasRealData: Boolean = false,
    val hasSimulatedData: Boolean = false,
    val totalWaterLitres: Double = 0.0,
    val totalElectricityKwh: Double = 0.0,
    val todayWaterLitres: Double = 0.0,
    val todayElectricityKwh: Double = 0.0,
    val weeklyWaterLitres: Double = 0.0,
    val weeklyElectricityKwh: Double = 0.0,
    val monthlyWaterLitres: Double = 0.0,
    val monthlyElectricityKwh: Double = 0.0,
    val previousWaterLitres: Double? = null,
    val previousElectricityKwh: Double? = null,
    val waterComparisonPct: Double? = null,
    val electricityComparisonPct: Double? = null,
    val waterSeries: List<ChartDataPoint> = emptyList(),
    val electricitySeries: List<ChartDataPoint> = emptyList(),
    val recommendations: List<String> = emptyList(),
    val verifiedWaterReductionPct: Double? = null,
    val verifiedElectricityReductionPct: Double? = null
)

enum class AlertSeverity(val label: String) {
    LOW("Notice"),
    MEDIUM("Elevated"),
    HIGH("High Spike")
}

data class AnomalyAlert(
    val id: String,
    val resourceType: ResourceType,
    val title: String,
    val severity: AlertSeverity,
    val locationName: String,
    val currentQuantity: Double,
    val baselineQuantity: Double,
    val increasePct: Double,
    val explanation: String,
    val correctiveAction: String,
    val disclaimer: String = "Suspected wastage — not confirmed physical leakage",
    val detectedDateMillis: Long,
    val simulated: Boolean
)

data class BadgeItem(
    val id: String,
    val title: String,
    val description: String,
    val pointsBonus: Int,
    val unlocked: Boolean
)

data class ConservationChallenge(
    val id: String,
    val title: String,
    val description: String,
    val progressText: String,
    val progressFraction: Float,
    val rewardPoints: Int,
    val completed: Boolean
)

enum class DateFilterRange(val label: String, val days: Int?) {
    ALL("All Time", null),
    LAST_7_DAYS("7 Days", 7),
    LAST_30_DAYS("30 Days", 30),
    LAST_90_DAYS("90 Days", 90)
}
