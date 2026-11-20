package com.shawn.iptvplayer.data.epg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class XmlTvTimestampTest {
    @Test
    fun parsesUtcTimestamp() {
        val actual = XmlTvTimestamp.parse("20261120120000 +0000")
        assertEquals(Instant.parse("2026-11-20T12:00:00Z").toEpochMilli(), actual)
    }

    @Test
    fun normalizesOffsetTimestampToUtc() {
        val actual = XmlTvTimestamp.parse("20261120120000 +0400")
        assertEquals(Instant.parse("2026-11-20T08:00:00Z").toEpochMilli(), actual)
    }

    @Test
    fun rejectsBlankAndMalformedTimestamps() {
        assertEquals(0L, XmlTvTimestamp.parse(""))
        assertEquals(0L, XmlTvTimestamp.parse("not-a-timestamp"))
        assertEquals(0L, XmlTvTimestamp.parse("20261120120000 +0000 trailing"))
        assertEquals(0L, XmlTvTimestamp.parse("20261340129999 +0000"))
    }

    @Test
    fun parsesMinutePrecisionTimestamp() {
        val actual = XmlTvTimestamp.parse("202611201230 +0000")
        assertTrue(actual > 0L)
        assertEquals(Instant.parse("2026-11-20T12:30:00Z").toEpochMilli(), actual)
    }
}
