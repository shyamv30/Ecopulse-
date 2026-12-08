package com.example

import com.example.domain.MonitoringAnalyticsEngine
import com.example.model.LocationCategory
import com.example.model.PeriodType
import com.example.model.ResourceType
import com.example.model.ConsumptionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitoringAnalyticsEngineTest {

    @Test
    fun emptyRecords_returnsNoData() {
        val metrics = MonitoringAnalyticsEngine.computeMetrics(emptyList())
        assertFalse(metrics.hasData)
        assertEquals(0.0, metrics.totalWaterLitres, 0.001)
        assertEquals(0.0, metrics.totalElectricityKwh, 0.001)
        assertTrue(MonitoringAnalyticsEngine.detectAnomalies(emptyList()).isEmpty())
    }

    @Test
    fun anomalyDetection_requiresAtLeastThreeRecords_andFlagsSpike() {
        val dayMs = 24L * 60L * 60L * 1000L
        val baseTime = MonitoringAnalyticsEngine.startOfDayMillis(System.currentTimeMillis())

        val twoRecords = listOf(
            sampleRecord("1", ResourceType.WATER, 100.0, baseTime - 2 * dayMs),
            sampleRecord("2", ResourceType.WATER, 300.0, baseTime - 1 * dayMs)
        )
        assertTrue(MonitoringAnalyticsEngine.detectAnomalies(twoRecords).isEmpty())

        val threeWithSpike = listOf(
            sampleRecord("1", ResourceType.WATER, 100.0, baseTime - 3 * dayMs),
            sampleRecord("2", ResourceType.WATER, 110.0, baseTime - 2 * dayMs),
            sampleRecord("3", ResourceType.WATER, 250.0, baseTime - 1 * dayMs)
        )
        val alerts = MonitoringAnalyticsEngine.detectAnomalies(threeWithSpike)
        assertEquals(1, alerts.size)
        assertTrue(alerts.first().disclaimer.contains("Suspected", ignoreCase = true))
    }

    private fun sampleRecord(
        id: String,
        resource: ResourceType,
        qty: Double,
        dateMillis: Long
    ) = ConsumptionRecord(
        id = id,
        userId = "u1",
        resourceType = resource.name,
        locationId = "l1",
        locationName = "Lab 1",
        locationCategory = LocationCategory.LABORATORY.name,
        quantity = qty,
        unit = resource.unit,
        periodType = PeriodType.DAILY.name,
        recordDateMillis = dateMillis,
        simulated = false
    )
}
