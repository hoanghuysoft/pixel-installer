package com.techfox.pixelinstaller.updater.worker

import org.junit.Assert.assertEquals
import org.junit.Test

class PeriodicUpdateCheckWorkerTest {

    @Test
    fun parseIntervalHours_returnsDefaultForNullOrInvalid() {
        assertEquals(PeriodicUpdateCheckWorker.DEFAULT_INTERVAL_HOURS, PeriodicUpdateCheckWorker.parseIntervalHours(null))
        assertEquals(PeriodicUpdateCheckWorker.DEFAULT_INTERVAL_HOURS, PeriodicUpdateCheckWorker.parseIntervalHours(""))
        assertEquals(PeriodicUpdateCheckWorker.DEFAULT_INTERVAL_HOURS, PeriodicUpdateCheckWorker.parseIntervalHours("abc"))
    }

    @Test
    fun parseIntervalHours_parsesZeroAndPositiveValues() {
        assertEquals(0L, PeriodicUpdateCheckWorker.parseIntervalHours("0"))
        assertEquals(6L, PeriodicUpdateCheckWorker.parseIntervalHours("6"))
        assertEquals(24L, PeriodicUpdateCheckWorker.parseIntervalHours("24"))
        assertEquals(48L, PeriodicUpdateCheckWorker.parseIntervalHours("48"))
    }
}
