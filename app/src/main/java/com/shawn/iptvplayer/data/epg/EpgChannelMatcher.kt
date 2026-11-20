package com.shawn.iptvplayer.data.epg

/** Conservative XMLTV-to-playlist matching: ambiguous partial matches are never auto-selected. */
internal object EpgChannelMatcher {
    data class Candidate(val itemId: String, val name: String)

    fun findUniqueMatch(xmltvName: String, candidates: List<Candidate>): String? {
        val key = normalize(xmltvName)
        if (key.isBlank()) return null

        val exact = candidates.filter { normalize(it.name) == key }
        if (exact.size == 1) return exact.single().itemId
        if (exact.isNotEmpty() || key.length < 4) return null

        val partial = candidates.filter {
            val candidate = normalize(it.name)
            candidate.length >= 4 && (candidate.contains(key) || key.contains(candidate))
        }
        return partial.singleOrNull()?.itemId
    }

    private fun normalize(value: String): String =
        value.lowercase().filter { it.isLetterOrDigit() }
}
