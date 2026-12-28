package com.glarry.filemanager

import com.glarry.filemanager.core.common.Formatters
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressFormatTest {
    @Test
    fun progressPercentHandlesEdgesWithoutOverflowOrPrematureHundred() {
        assertEquals(0, Formatters.progressPercent(0L, 0L))
        assertEquals(0, Formatters.progressPercent(50L, 0L))
        assertEquals(0, Formatters.progressPercent(-5L, 100L))
        assertEquals(0, Formatters.progressPercent(1L, 1_000L))
        assertEquals(42, Formatters.progressPercent(420L, 1_000L))
        assertEquals(99, Formatters.progressPercent(999_999L, 1_000_000L))
        assertEquals(100, Formatters.progressPercent(1_000L, 1_000L))
        assertEquals(100, Formatters.progressPercent(1_500L, 1_000L))
        assertEquals(50, Formatters.progressPercent(50L * 1024 * 1024 * 1024, 100L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatProgressSummaryShowsDoneAndRemaining() {
        assertEquals("42% done • 58% left", Formatters.formatProgressSummary(42))
        assertEquals(
            "42% done • 58% left (12.4 MB / 29.5 MB)",
            Formatters.formatProgressSummary(42, "12.4 MB / 29.5 MB")
        )
        assertEquals("0% done • 100% left", Formatters.formatProgressSummary(-10))
        assertEquals("100% done • 0% left", Formatters.formatProgressSummary(150))
    }
}
