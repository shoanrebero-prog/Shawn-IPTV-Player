package com.shawn.iptvplayer.data.epg

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpgChannelMatcherTest {
    private val channels = listOf(
        EpgChannelMatcher.Candidate("colors-kn", "Kannada-Colors"),
        EpgChannelMatcher.Candidate("news", "News 18"),
        EpgChannelMatcher.Candidate("sport-a", "Sports One"),
        EpgChannelMatcher.Candidate("sport-b", "Sports Two")
    )

    @Test
    fun matchesUniquePartialChannelNameIgnoringPunctuation() {
        assertEquals("colors-kn", EpgChannelMatcher.findUniqueMatch("Colors", channels))
    }

    @Test
    fun matchesExactName() {
        assertEquals("news", EpgChannelMatcher.findUniqueMatch("News 18", channels))
    }

    @Test
    fun refusesAmbiguousPartialMatches() {
        assertNull(EpgChannelMatcher.findUniqueMatch("Sports", channels))
    }

    @Test
    fun refusesTooShortOrBlankNames() {
        assertNull(EpgChannelMatcher.findUniqueMatch("TV", channels))
        assertNull(EpgChannelMatcher.findUniqueMatch("", channels))
    }
}
