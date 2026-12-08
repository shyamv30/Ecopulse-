package com.example.domain

import com.example.model.AlertSeverity
import com.example.model.AnomalyAlert
import com.example.model.BadgeItem
import com.example.model.ChartDataPoint
import com.example.model.ConservationChallenge
import com.example.model.ConsumptionMetrics
import com.example.model.ConsumptionRecord
import com.example.model.DateFilterRange
import com.example.model.LocationCategory
import com.example.model.PeriodType
import com.example.model.ResourceType
import com.example.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

object MonitoringAnalyticsEngine {

    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun startOfDayMillis(millis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun filterRecords(
        records: List<ConsumptionRecord>,
        resourceFilter: ResourceType? = null,
        locationIdFilter: String? = null,
        dateRange: DateFilterRange = DateFilterRange.ALL,
        includeSimulated: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ConsumptionRecord> {
        val cutoffMillis = dateRange.days?.let { startOfDayMillis(nowMillis) - (it - 1) * DAY_MILLIS }
        return records.filter { record ->
            (resourceFilter == null || record.parsedResource == resourceFilter) &&
                (locationIdFilter.isNullOrBlank() || record.locationId == locationIdFilter || record.locationName == locationIdFilter) &&
                (cutoffMillis == null || record.recordDateMillis >= cutoffMillis) &&
                (includeSimulated || !record.simulated)
        }
    }

    fun computeMetrics(
        records: List<ConsumptionRecord>,
        nowMillis: Long = System.currentTimeMillis()
    ): ConsumptionMetrics {
        if (records.isEmpty()) {
            return ConsumptionMetrics(hasData = false)
        }

        val todayStart = startOfDayMillis(nowMillis)
        val weekStart = todayStart - 6L * DAY_MILLIS
        val prevWeekStart = weekStart - 7L * DAY_MILLIS
        val monthStart = todayStart - 29L * DAY_MILLIS
        val prevMonthStart = monthStart - 30L * DAY_MILLIS

        val water = records.filter { it.parsedResource == ResourceType.WATER }
        val electricity = records.filter { it.parsedResource == ResourceType.ELECTRICITY }

        val totalWater = water.sumOf { it.quantity }
        val totalElec = electricity.sumOf { it.quantity }

        val todayWater = water.filter { startOfDayMillis(it.recordDateMillis) == todayStart }.sumOf { it.quantity }
        val todayElec = electricity.filter { startOfDayMillis(it.recordDateMillis) == todayStart }.sumOf { it.quantity }

        val weeklyWater = water.filter { it.recordDateMillis in weekStart..(todayStart + DAY_MILLIS - 1) }.sumOf { it.quantity }
        val weeklyElec = electricity.filter { it.recordDateMillis in weekStart..(todayStart + DAY_MILLIS - 1) }.sumOf { it.quantity }

        val monthlyWater = water.filter { it.recordDateMillis in monthStart..(todayStart + DAY_MILLIS - 1) }.sumOf { it.quantity }
        val monthlyElec = electricity.filter { it.recordDateMillis in monthStart..(todayStart + DAY_MILLIS - 1) }.sumOf { it.quantity }

        // Previous period comparison: prefer week-over-week if prior week has data, else compare latest vs prior records
        val prevWeekWater = water.filter { it.recordDateMillis in prevWeekStart until weekStart }.sumOf { it.quantity }
        val prevWeekElec = electricity.filter { it.recordDateMillis in prevWeekStart until weekStart }.sumOf { it.quantity }

        val (prevWaterVal, waterPct) = computeComparison(water, weeklyWater, prevWeekWater)
        val (prevElecVal, elecPct) = computeComparison(electricity, weeklyElec, prevWeekElec)

        val dateFormat = SimpleDateFormat("dd MMM", Locale.getDefault())
        val waterSeries = buildSeries(water, dateFormat)
        val elecSeries = buildSeries(electricity, dateFormat)

        val realWater = water.filter { !it.simulated }
        val realElec = electricity.filter { !it.simulated }
        val verifiedWaterReduction = computeRealReductionPct(realWater, weekStart, prevWeekStart, todayStart)
        val verifiedElecReduction = computeRealReductionPct(realElec, weekStart, prevWeekStart, todayStart)

        val recommendations = buildRecommendations(
            water = water,
            electricity = electricity,
            waterChangePct = waterPct,
            elecChangePct = elecPct
        )

        return ConsumptionMetrics(
            hasData = true,
            hasRealData = records.any { !it.simulated },
            hasSimulatedData = records.any { it.simulated },
            totalWaterLitres = totalWater,
            totalElectricityKwh = totalElec,
            todayWaterLitres = todayWater,
            todayElectricityKwh = todayElec,
            weeklyWaterLitres = weeklyWater,
            weeklyElectricityKwh = weeklyElec,
            monthlyWaterLitres = monthlyWater,
            monthlyElectricityKwh = monthlyElec,
            previousWaterLitres = prevWaterVal,
            previousElectricityKwh = prevElecVal,
            waterComparisonPct = waterPct,
            electricityComparisonPct = elecPct,
            waterSeries = waterSeries,
            electricitySeries = elecSeries,
            recommendations = recommendations,
            verifiedWaterReductionPct = verifiedWaterReduction,
            verifiedElectricityReductionPct = verifiedElecReduction
        )
    }

    private fun computeComparison(
        resourceRecords: List<ConsumptionRecord>,
        currentWeekTotal: Double,
        prevWeekTotal: Double
    ): Pair<Double?, Double?> {
        if (resourceRecords.size < 2) return null to null
        if (prevWeekTotal > 0.0 && currentWeekTotal > 0.0) {
            val pct = ((currentWeekTotal - prevWeekTotal) / prevWeekTotal) * 100.0
            return prevWeekTotal to pct
        }
        val sorted = resourceRecords.sortedBy { it.recordDateMillis }
        val latest = sorted.last().quantity
        val previousAvg = sorted.dropLast(1).map { it.quantity }.average()
        if (previousAvg <= 0.0) return null to null
        val pct = ((latest - previousAvg) / previousAvg) * 100.0
        return previousAvg to pct
    }

    private fun computeRealReductionPct(
        realRecords: List<ConsumptionRecord>,
        weekStart: Long,
        prevWeekStart: Long,
        todayStart: Long
    ): Double? {
        if (realRecords.size < 2) return null
        val currentWeek = realRecords.filter { it.recordDateMillis in weekStart..(todayStart + DAY_MILLIS - 1) }.sumOf { it.quantity }
        val prevWeek = realRecords.filter { it.recordDateMillis in prevWeekStart until weekStart }.sumOf { it.quantity }
        if (prevWeek > 0.0 && currentWeek > 0.0) {
            val reduction = ((prevWeek - currentWeek) / prevWeek) * 100.0
            return if (reduction > 0.0) reduction else null
        }
        val sorted = realRecords.sortedBy { it.recordDateMillis }
        val latest = sorted.last().quantity
        val baseline = sorted.dropLast(1).map { it.quantity }.average()
        if (baseline <= 0.0) return null
        val reduction = ((baseline - latest) / baseline) * 100.0
        return if (reduction > 0.0) reduction else null
    }

    private fun buildSeries(
        records: List<ConsumptionRecord>,
        dateFormat: SimpleDateFormat
    ): List<ChartDataPoint> {
        if (records.isEmpty()) return emptyList()
        return records
            .groupBy { startOfDayMillis(it.recordDateMillis) }
            .toSortedMap()
            .entries
            .toList()
            .takeLast(14)
            .map { (dayMillis, dayRecords) ->
                ChartDataPoint(
                    label = dateFormat.format(Date(dayMillis)),
                    value = dayRecords.sumOf { it.quantity },
                    dateMillis = dayMillis,
                    simulated = dayRecords.all { it.simulated }
                )
            }
    }

    private fun buildRecommendations(
        water: List<ConsumptionRecord>,
        electricity: List<ConsumptionRecord>,
        waterChangePct: Double?,
        elecChangePct: Double?
    ): List<String> {
        val tips = mutableListOf<String>()
        if (waterChangePct != null && waterChangePct > 15.0) {
            tips += "Water consumption rose by ${waterChangePct.roundToInt()}% compared to your previous baseline. Inspect washroom taps and kitchen fixtures for suspected wastage."
        } else if (water.isNotEmpty()) {
            val topWaterLoc = water.groupBy { it.locationName }.maxByOrNull { (_, list) -> list.sumOf { it.quantity } }?.key
            if (!topWaterLoc.isNullOrBlank()) {
                tips += "$topWaterLoc is your highest water-consuming zone. Consider scheduling periodic fixture checks and flow-aerator maintenance."
            }
        }
        if (elecChangePct != null && elecChangePct > 15.0) {
            tips += "Electricity demand climbed ${elecChangePct.roundToInt()}% above prior records. Audit classrooms, labs, and offices for idle lights, fans, or standby equipment."
        } else if (electricity.isNotEmpty()) {
            val topElecLoc = electricity.groupBy { it.locationName }.maxByOrNull { (_, list) -> list.sumOf { it.quantity } }?.key
            if (!topElecLoc.isNullOrBlank()) {
                tips += "$topElecLoc accounts for the largest electricity load. Turning off idle HVAC, fans, and lighting after hours can cut waste significantly."
            }
        }
        if (tips.isEmpty()) {
            tips += "Continue logging consistent readings across locations so EcoPulse can establish accurate seasonal conservation baselines."
        }
        return tips
    }

    /**
     * Software-based anomaly detection:
     * Requires sufficient historical data (>= 3 records of the same resource & period type,
     * or >= 3 records of the same resource). Never fires on 1-2 initial records.
     */
    fun detectAnomalies(records: List<ConsumptionRecord>): List<AnomalyAlert> {
        if (records.size < 3) return emptyList()

        val alerts = mutableListOf<AnomalyAlert>()
        val groupedByResourceAndPeriod = records.groupBy { it.parsedResource to it.parsedPeriod }

        groupedByResourceAndPeriod.forEach { (key, group) ->
            val (resource, period) = key
            if (group.size < 3) return@forEach

            val sorted = group.sortedBy { it.recordDateMillis }
            // Evaluate each entry from index 2 onward against prior history
            for (i in 2 until sorted.size) {
                val current = sorted[i]
                val history = sorted.subList(0, i).map { it.quantity }
                val mean = history.average()
                if (mean <= 0.0) continue

                val variance = history.map { (it - mean) * (it - mean) }.average()
                val stdDev = sqrt(variance)
                val increaseRatio = (current.quantity - mean) / mean
                val increasePct = increaseRatio * 100.0
                val zScore = if (stdDev > 0.01) (current.quantity - mean) / stdDev else 0.0

                val minDelta = when (resource) {
                    ResourceType.WATER -> when (period) {
                        PeriodType.DAILY -> 30.0
                        PeriodType.WEEKLY -> 150.0
                        PeriodType.MONTHLY -> 500.0
                    }
                    ResourceType.ELECTRICITY -> when (period) {
                        PeriodType.DAILY -> 3.0
                        PeriodType.WEEKLY -> 15.0
                        PeriodType.MONTHLY -> 50.0
                    }
                }

                val isSpike = (increaseRatio >= 0.40 || zScore >= 1.8) && (current.quantity - mean) >= minDelta
                if (isSpike) {
                    val severity = when {
                        increaseRatio >= 0.85 || zScore >= 2.6 -> AlertSeverity.HIGH
                        increaseRatio >= 0.55 || zScore >= 2.0 -> AlertSeverity.MEDIUM
                        else -> AlertSeverity.LOW
                    }
                    val formattedCurrent = formatQty(current.quantity, resource.unit)
                    val formattedMean = formatQty(mean, resource.unit)
                    val title = if (resource == ResourceType.WATER) {
                        "Unusual Water Spike at ${current.locationName}"
                    } else {
                        "Unusual Electricity Surge at ${current.locationName}"
                    }
                    val explanation = "Recorded $formattedCurrent (${period.label.lowercase()}) on ${formatShortDate(current.recordDateMillis)}, which is ${increasePct.roundToInt()}% higher than your historical average of $formattedMean across ${history.size} earlier entries."
                    val action = buildCorrectiveAction(resource, current.parsedCategory, current.locationName)
                    val disclaimer = if (resource == ResourceType.WATER) {
                        "Suspected wastage / possible leakage pattern — not a confirmed physical pipe leak"
                    } else {
                        "Suspected unnecessary electricity wastage — verify idle equipment, lighting, or fans"
                    }

                    alerts += AnomalyAlert(
                        id = "${current.id}_${current.recordDateMillis}",
                        resourceType = resource,
                        title = title,
                        severity = severity,
                        locationName = current.locationName,
                        currentQuantity = current.quantity,
                        baselineQuantity = mean,
                        increasePct = increasePct,
                        explanation = explanation,
                        correctiveAction = action,
                        disclaimer = disclaimer,
                        detectedDateMillis = current.recordDateMillis,
                        simulated = current.simulated
                    )
                }
            }
        }

        // Also detect 3-step consecutive rising pattern if no spike was already flagged on the last point
        ResourceType.entries.forEach { resource ->
            val resRecords = records.filter { it.parsedResource == resource }.sortedBy { it.recordDateMillis }
            if (resRecords.size >= 4) {
                val tail = resRecords.takeLast(3)
                val first = tail[0].quantity
                val second = tail[1].quantity
                val third = tail[2].quantity
                if (first > 0.0 && second > first * 1.12 && third > second * 1.12) {
                    val alreadyFlagged = alerts.any { it.detectedDateMillis == tail[2].recordDateMillis && it.resourceType == resource }
                    if (!alreadyFlagged) {
                        val risePct = ((third - first) / first) * 100.0
                        alerts += AnomalyAlert(
                            id = "trend_${resource.name}_${tail[2].recordDateMillis}",
                            resourceType = resource,
                            title = "Sustained Upward ${resource.label} Trend",
                            severity = AlertSeverity.MEDIUM,
                            locationName = tail[2].locationName,
                            currentQuantity = third,
                            baselineQuantity = first,
                            increasePct = risePct,
                            explanation = "${resource.label} usage increased over 3 consecutive entries from ${formatQty(first, resource.unit)} to ${formatQty(third, resource.unit)} (+${risePct.roundToInt()}%).",
                            correctiveAction = buildCorrectiveAction(resource, tail[2].parsedCategory, tail[2].locationName),
                            disclaimer = "Suspected gradual wastage pattern — not confirmed physical fault",
                            detectedDateMillis = tail[2].recordDateMillis,
                            simulated = tail.any { it.simulated }
                        )
                    }
                }
            }
        }

        return alerts.sortedByDescending { it.detectedDateMillis }
    }

    private fun buildCorrectiveAction(
        resource: ResourceType,
        category: LocationCategory,
        locationName: String
    ): String {
        return when (resource) {
            ResourceType.WATER -> when (category) {
                LocationCategory.WASHROOM -> "Inspect flush valves, automatic taps, and supply lines in $locationName for suspected slow drips, and log a wastage report if needed."
                LocationCategory.KITCHEN -> "Check dishwashing taps, RO overflow lines, and storage valves in $locationName for unintended continuous flow."
                LocationCategory.LABORATORY -> "Verify cooling water taps and lab sink valves in $locationName are fully closed after sessions."
                else -> "Audit water fixtures in $locationName, compare with occupancy schedule, and submit a wastage inspection report if high usage persists."
            }
            ResourceType.ELECTRICITY -> when (category) {
                LocationCategory.CLASSROOM -> "Verify projectors, ceiling fans, and lighting circuits in $locationName are switched off between classes."
                LocationCategory.LABORATORY -> "Check lab instruments, computers, and exhaust fans in $locationName for standby or after-hours operation."
                LocationCategory.OFFICE -> "Ensure workstations, AC units, and common-area lights in $locationName are powered down outside working hours."
                else -> "Review heavy appliances, unnecessary lighting, and fan schedules in $locationName, and report any faulty switches."
            }
        }
    }

    fun evaluateBadges(profile: UserProfile, metrics: ConsumptionMetrics): List<BadgeItem> {
        val unlockedIds = profile.badges.toSet()
        val hasWaterCut = (metrics.verifiedWaterReductionPct ?: 0.0) >= 10.0
        val hasElecCut = (metrics.verifiedElectricityReductionPct ?: 0.0) >= 10.0
        return listOf(
            BadgeItem(
                id = "badge_first_action",
                title = "Verified Saver",
                description = "Earn your first verified conservation points through real reduction or a resolved wastage report.",
                pointsBonus = 20,
                unlocked = "badge_first_action" in unlockedIds || profile.greenScore > 0L
            ),
            BadgeItem(
                id = "badge_water_guardian",
                title = "Water Guardian",
                description = "Achieve a verified 10%+ water consumption reduction compared to baseline.",
                pointsBonus = 30,
                unlocked = "badge_water_guardian" in unlockedIds || hasWaterCut
            ),
            BadgeItem(
                id = "badge_energy_sentinel",
                title = "Energy Sentinel",
                description = "Achieve a verified 10%+ electricity consumption reduction compared to baseline.",
                pointsBonus = 30,
                unlocked = "badge_energy_sentinel" in unlockedIds || hasElecCut
            ),
            BadgeItem(
                id = "badge_leak_buster",
                title = "Wastage Spotter",
                description = "Have at least 1 wastage report verified and resolved by an administrator.",
                pointsBonus = 50,
                unlocked = "badge_leak_buster" in unlockedIds || profile.resolvedReportsCount >= 1L
            ),
            BadgeItem(
                id = "badge_eco_champion",
                title = "EcoPulse Champion",
                description = "Reach 200+ Green Score points from verified conservation activities.",
                pointsBonus = 100,
                unlocked = "badge_eco_champion" in unlockedIds || profile.greenScore >= 200L
            )
        )
    }

    fun evaluateMonthlyChallenges(profile: UserProfile, metrics: ConsumptionMetrics): List<ConservationChallenge> {
        val waterCut = metrics.verifiedWaterReductionPct ?: 0.0
        val elecCut = metrics.verifiedElectricityReductionPct ?: 0.0
        val bestCut = maxOf(waterCut, elecCut)
        val resolved = profile.resolvedReportsCount.toInt()
        val actions = profile.conservedActionsCount.toInt()

        return listOf(
            ConservationChallenge(
                id = "ch_reduce_10",
                title = "10% Resource Cut",
                description = "Reduce verified water or electricity consumption by at least 10% vs your earlier baseline.",
                progressText = "${bestCut.roundToInt().coerceAtMost(10)}% / 10%",
                progressFraction = (bestCut / 10.0).toFloat().coerceIn(0f, 1f),
                rewardPoints = 30,
                completed = bestCut >= 10.0
            ),
            ConservationChallenge(
                id = "ch_resolved_reports",
                title = "Campus / Home Watch",
                description = "Report resource wastage and get 2 reports verified and resolved.",
                progressText = "${resolved.coerceAtMost(2)} / 2 resolved",
                progressFraction = (resolved / 2f).coerceIn(0f, 1f),
                rewardPoints = 100,
                completed = resolved >= 2
            ),
            ConservationChallenge(
                id = "ch_consistent_saver",
                title = "Conservation Streak",
                description = "Complete 3 verified conservation milestones this month.",
                progressText = "${actions.coerceAtMost(3)} / 3 milestones",
                progressFraction = (actions / 3f).coerceIn(0f, 1f),
                rewardPoints = 75,
                completed = actions >= 3
            )
        )
    }

    fun formatQty(value: Double, unit: String): String {
        val formatted = if (abs(value - value.toLong()) < 0.05) {
            String.format(Locale.getDefault(), "%,d", value.roundToInt())
        } else {
            String.format(Locale.getDefault(), "%,.1f", value)
        }
        return "$formatted $unit"
    }

    fun formatShortDate(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(millis))
    }
}
