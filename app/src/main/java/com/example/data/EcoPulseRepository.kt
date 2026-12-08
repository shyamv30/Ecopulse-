package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.MonitoringAnalyticsEngine
import com.example.model.AccountType
import com.example.model.AppNotification
import com.example.model.ConsumptionRecord
import com.example.model.EcoLocation
import com.example.model.LeaderboardEntry
import com.example.model.LocationCategory
import com.example.model.LocationScope
import com.example.model.NotificationType
import com.example.model.PeriodType
import com.example.model.ReportStatus
import com.example.model.ResourceType
import com.example.model.UserProfile
import com.example.model.UserStatus
import com.example.model.WastageReport
import com.example.model.WastageType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class EcoPulseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "shyamv3045@gmail.com"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing EcoPulse data.")
    }

    private fun isBootstrappedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun <T> Flow<T>.logAndRethrowFirestoreErrors(
        uid: String,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
        throw error
    }

    fun observeIsAdmin(userId: String): Flow<Boolean> = flow {
        if (userId.isBlank()) {
            emit(false)
            return@flow
        }
        if (isBootstrappedAdmin()) {
            emit(true)
            return@flow
        }
        val path = "admins/$userId"
        emitAll(
            db.collection("admins").document(userId)
                .snapshots()
                .map { snapshot -> snapshot.exists() || isBootstrappedAdmin() }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(isBootstrappedAdmin())
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrowFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        email: String,
        displayName: String,
        accountType: AccountType = AccountType.INDIVIDUAL,
        organizationName: String? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch" }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { email.substringBefore("@").ifBlank { "EcoPulse User" } }.take(80)
                val safeEmail = email.trim().ifBlank { "user-$uid@ecopulse.app" }.take(200)
                val profile = UserProfile(
                    userId = uid,
                    email = safeEmail,
                    displayName = safeName,
                    accountType = accountType.name,
                    organizationName = organizationName?.trim()?.takeIf { it.isNotBlank() }?.take(120)
                )
                docRef.set(profile.toCreateMap()).await()

                val lbMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "accountType" to accountType.name,
                    "organizationName" to organizationName?.trim()?.takeIf { it.isNotBlank() }?.take(120),
                    "greenScore" to 0L,
                    "badgeCount" to 0L,
                    "conservedActionsCount" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                db.collection("leaderboard").document(uid).set(lbMap as Map<String, Any>).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        displayName: String,
        accountType: AccountType,
        organizationName: String?
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Cannot update another user's profile" }
            val cleanName = displayName.trim()
            require(cleanName.length in 1..80) { "Display name must be 1 to 80 characters" }
            val cleanOrg = organizationName?.trim()?.take(120) ?: ""

            val updates = mapOf(
                "displayName" to cleanName,
                "accountType" to accountType.name,
                "organizationName" to cleanOrg,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).update(updates).await()

            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                lbRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "accountType" to accountType.name,
                        "organizationName" to cleanOrg,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CONSUMPTION RECORDS ---

    fun observeConsumptions(userId: String): Flow<List<ConsumptionRecord>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/consumptions"
        emitAll(
            db.collection("users").document(userId).collection("consumptions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConsumptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.recordDateMillis }
                }
                .logAndRethrowFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun addConsumptionRecord(
        userId: String,
        resourceType: ResourceType,
        locationId: String,
        locationName: String,
        locationCategory: LocationCategory,
        quantity: Double,
        periodType: PeriodType,
        recordDateMillis: Long,
        notes: String?,
        simulated: Boolean = false
    ): Result<String> {
        val path = "users/$userId/consumptions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanLoc = locationName.trim()
            require(cleanLoc.length in 1..80) { "Location name must be 1 to 80 characters" }
            require(quantity > 0.0 && quantity <= 10_000_000.0) { "Quantity must be greater than 0" }
            require(recordDateMillis > 0L) { "Invalid record date" }

            val docRef = db.collection("users").document(uid).collection("consumptions").document()
            val cleanNotes = notes?.trim()?.takeIf { it.isNotBlank() }?.take(300)
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "resourceType" to resourceType.name,
                "locationId" to locationId.trim().take(128),
                "locationName" to cleanLoc,
                "locationCategory" to locationCategory.name,
                "quantity" to quantity,
                "unit" to resourceType.unit,
                "periodType" to periodType.name,
                "recordDateMillis" to recordDateMillis,
                "notes" to cleanNotes,
                "simulated" to simulated,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.set(payload as Map<String, Any>).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConsumptionRecord(
        userId: String,
        recordId: String,
        resourceType: ResourceType,
        locationId: String,
        locationName: String,
        locationCategory: LocationCategory,
        quantity: Double,
        periodType: PeriodType,
        recordDateMillis: Long,
        notes: String?
    ): Result<Unit> {
        val path = "users/$userId/consumptions/$recordId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(recordId.isNotBlank())
            val cleanLoc = locationName.trim()
            require(cleanLoc.length in 1..80) { "Location name must be 1 to 80 characters" }
            require(quantity > 0.0 && quantity <= 10_000_000.0) { "Quantity must be greater than 0" }

            val cleanNotes = notes?.trim()?.take(300) ?: ""
            val updates = mapOf(
                "resourceType" to resourceType.name,
                "locationId" to locationId.trim().take(128),
                "locationName" to cleanLoc,
                "locationCategory" to locationCategory.name,
                "quantity" to quantity,
                "unit" to resourceType.unit,
                "periodType" to periodType.name,
                "recordDateMillis" to recordDateMillis,
                "notes" to cleanNotes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("consumptions").document(recordId)
                .update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConsumptionRecord(userId: String, recordId: String): Result<Unit> {
        val path = "users/$userId/consumptions/$recordId"
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank())
            db.collection("users").document(userId).collection("consumptions").document(recordId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun seedSimulationRecords(userId: String, locations: List<EcoLocation>): Result<Unit> {
        val path = "users/$userId/consumptions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val targetLoc = locations.firstOrNull()
            val locId = targetLoc?.id ?: ""
            val locName = targetLoc?.name ?: "Demo Washroom"
            val locCat = targetLoc?.parsedCategory ?: LocationCategory.WASHROOM

            val today = MonitoringAnalyticsEngine.startOfDayMillis(System.currentTimeMillis())
            val dayMs = 24L * 60L * 60L * 1000L
            val samplePoints = listOf(
                Triple(ResourceType.WATER, 5, 115.0),
                Triple(ResourceType.WATER, 4, 122.0),
                Triple(ResourceType.WATER, 3, 118.0),
                Triple(ResourceType.WATER, 2, 120.0),
                Triple(ResourceType.WATER, 1, 116.0),
                Triple(ResourceType.WATER, 0, 245.0), // Simulated anomaly spike
                Triple(ResourceType.ELECTRICITY, 5, 11.5),
                Triple(ResourceType.ELECTRICITY, 4, 12.1),
                Triple(ResourceType.ELECTRICITY, 3, 11.8),
                Triple(ResourceType.ELECTRICITY, 2, 12.4),
                Triple(ResourceType.ELECTRICITY, 1, 11.9),
                Triple(ResourceType.ELECTRICITY, 0, 23.8) // Simulated anomaly spike
            )

            val batch = db.batch()
            val col = db.collection("users").document(uid).collection("consumptions")
            samplePoints.forEach { (res, daysAgo, qty) ->
                val ref = col.document()
                val payload = mapOf(
                    "userId" to uid,
                    "resourceType" to res.name,
                    "locationId" to locId,
                    "locationName" to if (res == ResourceType.WATER) locName else "Demo Classroom",
                    "locationCategory" to if (res == ResourceType.WATER) locCat.name else LocationCategory.CLASSROOM.name,
                    "quantity" to qty,
                    "unit" to res.unit,
                    "periodType" to PeriodType.DAILY.name,
                    "recordDateMillis" to (today - daysAgo * dayMs),
                    "notes" to "Simulation mode demonstration entry",
                    "simulated" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(ref, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearSimulatedRecords(userId: String, currentRecords: List<ConsumptionRecord>): Result<Unit> {
        val path = "users/$userId/consumptions"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val simIds = currentRecords.filter { it.simulated && it.id.isNotBlank() }.map { it.id }
            if (simIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            val col = db.collection("users").document(uid).collection("consumptions")
            simIds.forEach { id -> batch.delete(col.document(id)) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LOCATIONS & QR CODES ---

    fun observeLocations(userId: String, isAdmin: Boolean): Flow<List<EcoLocation>> = flow {
        require(userId.isNotBlank())
        if (isAdmin) {
            emitAll(
                db.collection("locations")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(EcoLocation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.name.lowercase() }
                    }
                    .logAndRethrowFirestoreErrors(userId, OperationType.LIST, "locations")
            )
        } else {
            val ownFlow = db.collection("locations")
                .whereEqualTo("ownerId", userId)
                .snapshots()
                .map { it.toObjects(EcoLocation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            val instFlow = db.collection("locations")
                .whereEqualTo("scope", LocationScope.INSTITUTIONAL.name)
                .snapshots()
                .map { it.toObjects(EcoLocation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

            emitAll(
                combine(ownFlow, instFlow) { own, inst ->
                    (own + inst).distinctBy { it.id }.sortedBy { it.name.lowercase() }
                }.logAndRethrowFirestoreErrors(userId, OperationType.LIST, "locations")
            )
        }
    }

    suspend fun createLocation(
        userId: String,
        name: String,
        category: LocationCategory,
        buildingOrZone: String?,
        scope: LocationScope,
        isAdmin: Boolean
    ): Result<EcoLocation> {
        val path = "locations"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "Location name must be 1 to 80 characters" }
            val enforcedScope = if (isAdmin) scope else LocationScope.PERSONAL

            val docRef = db.collection("locations").document()
            val qrValue = "ECOPULSE_LOC:${docRef.id}"
            val cleanZone = buildingOrZone?.trim()?.takeIf { it.isNotBlank() }?.take(80)
            val payload = mutableMapOf<String, Any?>(
                "ownerId" to uid,
                "name" to cleanName,
                "category" to category.name,
                "buildingOrZone" to cleanZone,
                "qrCodeValue" to qrValue,
                "scope" to enforcedScope.name,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.set(payload as Map<String, Any>).await()
            Result.success(
                EcoLocation(
                    id = docRef.id,
                    ownerId = uid,
                    name = cleanName,
                    category = category.name,
                    buildingOrZone = cleanZone,
                    qrCodeValue = qrValue,
                    scope = enforcedScope.name,
                    active = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLocationActive(locationId: String, active: Boolean): Result<Unit> {
        val path = "locations/$locationId"
        return try {
            requireUserId()
            db.collection("locations").document(locationId)
                .update(mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteLocation(locationId: String): Result<Unit> {
        val path = "locations/$locationId"
        return try {
            requireUserId()
            db.collection("locations").document(locationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- WASTAGE REPORTS ---

    fun observeMyReports(userId: String): Flow<List<WastageReport>> = flow {
        require(userId.isNotBlank())
        val path = "reports"
        emitAll(
            db.collection("reports")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WastageReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrowFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeAllReportsForAdmin(userId: String): Flow<List<WastageReport>> = flow {
        require(userId.isNotBlank())
        val path = "reports"
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(WastageReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrowFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun submitWastageReport(
        userId: String,
        reporterName: String,
        wastageType: WastageType,
        resourceType: ResourceType,
        locationId: String,
        locationName: String,
        locationCategory: LocationCategory,
        description: String,
        photoDataBase64: String?
    ): Result<String> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanDesc = description.trim()
            require(cleanDesc.length in 5..500) { "Description must be 5 to 500 characters" }
            val cleanLoc = locationName.trim()
            require(cleanLoc.length in 1..80) { "Location name must be 1 to 80 characters" }
            val safePhoto = photoDataBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 }

            val dateTag = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
            val rand = Random.nextInt(1000, 9999)
            val reportCode = "ECP-$dateTag-$rand"

            val docRef = db.collection("reports").document()
            val payload = mutableMapOf<String, Any?>(
                "reportCode" to reportCode,
                "userId" to uid,
                "reporterName" to reporterName.trim().ifBlank { "EcoPulse Member" }.take(80),
                "wastageType" to wastageType.name,
                "resourceType" to resourceType.name,
                "locationId" to locationId.trim().take(128),
                "locationName" to cleanLoc,
                "locationCategory" to locationCategory.name,
                "description" to cleanDesc,
                "photoDataBase64" to safePhoto,
                "status" to ReportStatus.SUBMITTED.name,
                "rewardPointsAwarded" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            docRef.set(payload as Map<String, Any>).await()
            Result.success(reportCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateReportByAdmin(
        report: WastageReport,
        newStatus: ReportStatus,
        adminComment: String?,
        awardPoints: Long
    ): Result<Unit> {
        val path = "reports/${report.id}"
        return try {
            requireUserId()
            require(report.id.isNotBlank())
            val safeComment = adminComment?.trim()?.take(400) ?: ""
            val pointsDelta = if (newStatus == ReportStatus.RESOLVED && report.rewardPointsAwarded == 0L) {
                awardPoints.coerceIn(0L, 500L)
            } else 0L
            val totalPointsForReport = report.rewardPointsAwarded + pointsDelta

            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "rewardPointsAwarded" to totalPointsForReport,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeComment.isNotBlank()) {
                updates["adminComment"] = safeComment
            }
            db.collection("reports").document(report.id).update(updates).await()

            // Notify reporter of status change
            createNotificationInternal(
                targetUserId = report.userId,
                type = NotificationType.REPORT_STATUS,
                title = "Report ${report.reportCode}: ${newStatus.label}",
                message = if (safeComment.isNotBlank()) {
                    "Status changed to ${newStatus.label}. Note: $safeComment"
                } else {
                    "Your wastage report at ${report.locationName} is now ${newStatus.label}."
                },
                referenceId = report.id
            )

            // If resolved and points awarded, credit reporter's verified Green Score & leaderboard
            if (pointsDelta > 0L) {
                val userRef = db.collection("users").document(report.userId)
                val userSnap = userRef.get().await()
                if (userSnap.exists()) {
                    val currentScore = (userSnap.getLong("greenScore") ?: 0L)
                    val currentResolved = (userSnap.getLong("resolvedReportsCount") ?: 0L)
                    val currentActions = (userSnap.getLong("conservedActionsCount") ?: 0L)
                    @Suppress("UNCHECKED_CAST")
                    val existingBadges = (userSnap.get("badges") as? List<String>)?.toMutableSet() ?: mutableSetOf()
                    existingBadges.add("badge_first_action")
                    existingBadges.add("badge_leak_buster")
                    val newScore = currentScore + pointsDelta
                    if (newScore >= 200L) existingBadges.add("badge_eco_champion")

                    userRef.update(
                        mapOf(
                            "greenScore" to newScore,
                            "resolvedReportsCount" to (currentResolved + 1L),
                            "conservedActionsCount" to (currentActions + 1L),
                            "badges" to existingBadges.toList().take(25),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()

                    val lbRef = db.collection("leaderboard").document(report.userId)
                    if (lbRef.get().await().exists()) {
                        lbRef.update(
                            mapOf(
                                "greenScore" to newScore,
                                "badgeCount" to existingBadges.size.toLong(),
                                "conservedActionsCount" to (currentActions + 1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }

                    createNotificationInternal(
                        targetUserId = report.userId,
                        type = NotificationType.ACHIEVEMENT,
                        title = "+$pointsDelta Green Score Points!",
                        message = "Your verified wastage report (${report.reportCode}) was resolved. Thank you for conserving resources!",
                        referenceId = report.id
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- VERIFIED CONSERVATION REWARDS & LEADERBOARD ---

    suspend fun awardVerifiedConservation(
        userId: String,
        points: Long,
        newBadgeIds: List<String>,
        milestoneTitle: String,
        milestoneMessage: String
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val profile = snap.toObject(UserProfile::class.java) ?: return Result.failure(IllegalStateException("Profile missing"))

            val updatedBadges = (profile.badges + newBadgeIds + "badge_first_action").distinct().take(25)
            val newScore = (profile.greenScore + points).coerceAtMost(1_000_000L)
            val finalBadges = if (newScore >= 200L) (updatedBadges + "badge_eco_champion").distinct().take(25) else updatedBadges
            val newActions = profile.conservedActionsCount + 1L

            userRef.update(
                mapOf(
                    "greenScore" to newScore,
                    "conservedActionsCount" to newActions,
                    "badges" to finalBadges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(uid)
            if (lbRef.get().await().exists()) {
                lbRef.update(
                    mapOf(
                        "greenScore" to newScore,
                        "badgeCount" to finalBadges.size.toLong(),
                        "conservedActionsCount" to newActions,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            createNotificationInternal(
                targetUserId = uid,
                type = NotificationType.ACHIEVEMENT,
                title = milestoneTitle,
                message = milestoneMessage,
                referenceId = null
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeLeaderboard(userId: String): Flow<List<LeaderboardEntry>> = flow {
        require(userId.isNotBlank())
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.greenScore }
                }
                .logAndRethrowFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    // --- NOTIFICATIONS ---

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrowFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun createNotification(
        userId: String,
        type: NotificationType,
        title: String,
        message: String,
        referenceId: String? = null
    ): Result<Unit> {
        val path = "users/$userId/notifications"
        return try {
            requireUserId()
            createNotificationInternal(userId, type, title, message, referenceId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun createNotificationInternal(
        targetUserId: String,
        type: NotificationType,
        title: String,
        message: String,
        referenceId: String?
    ) {
        val docRef = db.collection("users").document(targetUserId).collection("notifications").document()
        val payload = mutableMapOf<String, Any?>(
            "userId" to targetUserId,
            "type" to type.name,
            "title" to title.trim().ifBlank { "EcoPulse Notice" }.take(100),
            "message" to message.trim().ifBlank { "Check your conservation dashboard." }.take(350),
            "read" to false,
            "referenceId" to referenceId?.takeIf { it.isNotBlank() }?.take(128),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        @Suppress("UNCHECKED_CAST")
        docRef.set(payload as Map<String, Any>).await()
    }

    suspend fun markNotificationRead(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.collection("users").document(uid).collection("notifications").document(notificationId)
                .update(mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(userId: String, notificationId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("users").document(userId).collection("notifications").document(notificationId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN STREAMS & USER MANAGEMENT ---

    fun observeAllUsersForAdmin(userId: String): Flow<List<UserProfile>> = flow {
        require(userId.isNotBlank())
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.greenScore }
                }
                .logAndRethrowFirestoreErrors(userId, OperationType.LIST, "users")
        )
    }

    fun observeInstitutionConsumptionsForAdmin(userId: String): Flow<List<ConsumptionRecord>> = flow {
        require(userId.isNotBlank())
        emitAll(
            db.collectionGroup("consumptions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ConsumptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.recordDateMillis }
                }
                .logAndRethrowFirestoreErrors(userId, OperationType.LIST, "consumptions")
        )
    }

    suspend fun setUserStatusByAdmin(targetUserId: String, status: UserStatus): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            requireUserId()
            db.collection("users").document(targetUserId)
                .update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun grantAdminRole(targetUserId: String): Result<Unit> {
        val path = "admins/$targetUserId"
        return try {
            val adminUid = requireUserId()
            db.collection("admins").document(targetUserId).set(
                mapOf(
                    "userId" to targetUserId,
                    "grantedBy" to adminUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
