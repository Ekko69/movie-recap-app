package com.threepointogames.movierecap.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeRulesTest {

    private val tenMin = 600_000L

    @Test
    fun `positions at or under 10s are not resumable`() {
        assertFalse(ResumeRules.isResumable(0L, tenMin))
        assertFalse(ResumeRules.isResumable(10_000L, tenMin))
        assertTrue(ResumeRules.isResumable(10_001L, tenMin))
    }

    @Test
    fun `positions at or past 95 percent are not resumable and count as finished`() {
        val ninetyFive = (tenMin * 0.95).toLong()
        assertTrue(ResumeRules.isResumable(ninetyFive - 1, tenMin))
        assertFalse(ResumeRules.isResumable(ninetyFive, tenMin))
        assertTrue(ResumeRules.isFinished(ninetyFive, tenMin))
        assertFalse(ResumeRules.isFinished(ninetyFive - 1, tenMin))
    }

    @Test
    fun `unknown duration is never resumable or finished`() {
        assertFalse(ResumeRules.isResumable(60_000L, 0L))
        assertFalse(ResumeRules.isFinished(60_000L, 0L))
        assertFalse(ResumeRules.isResumable(null))
    }

    @Test
    fun `upsert replaces existing entry, keeps newest first and caps size`() {
        val entries = (1..50).map { PlaybackProgress("m$it", 20_000, tenMin, updatedAt = 1000L - it) }
        val updated = ResumeRules.upsert(entries, PlaybackProgress("m10", 30_000, tenMin, 5000L))
        assertEquals(50, updated.size)
        assertEquals("m10", updated.first().movieId)
        assertEquals(30_000L, updated.first().positionMs)
        assertEquals(1, updated.count { it.movieId == "m10" })

        val added = ResumeRules.upsert(entries, PlaybackProgress("new", 30_000, tenMin, 5000L))
        assertEquals(50, added.size)
        assertEquals("new", added.first().movieId)
        assertFalse(added.any { it.movieId == "m50" }) // oldest dropped
    }

    @Test
    fun `formatPosition renders m ss and h mm ss`() {
        assertEquals("0:00", ResumeRules.formatPosition(0))
        assertEquals("1:05", ResumeRules.formatPosition(65_000))
        assertEquals("12:34", ResumeRules.formatPosition(754_999))
        assertEquals("1:02:03", ResumeRules.formatPosition(3_723_000))
    }

    @Test
    fun `fraction is clamped`() {
        assertEquals(0.5f, PlaybackProgress("a", 300_000, tenMin, 0).fraction, 0.0001f)
        assertEquals(0f, PlaybackProgress("a", 300_000, 0, 0).fraction, 0.0001f)
    }
}
