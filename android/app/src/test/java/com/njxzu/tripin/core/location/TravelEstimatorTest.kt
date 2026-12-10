package com.njxzu.tripin.core.location

import org.junit.Assert.assertEquals
import org.junit.Test

class TravelEstimatorTest {
    @Test
    fun formatsLegs() {
        assertEquals("", TravelEstimator.estimateString(20.0))
        assertEquals("🚶 400 m · ~1 min", TravelEstimator.estimateString(400.0))
        assertEquals("🚗 ~5.0 km · ~12 min", TravelEstimator.estimateString(5000.0))
    }
}
