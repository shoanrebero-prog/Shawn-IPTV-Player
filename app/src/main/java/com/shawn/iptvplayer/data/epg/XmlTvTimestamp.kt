package com.shawn.iptvplayer.data.epg

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Parses common XMLTV timestamp formats to UTC epoch milliseconds. */
internal object XmlTvTimestamp {
    fun parse(raw: String): Long {
        val value = raw.trim()
        if (value.isBlank()) return 0L
        val patterns = listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmm Z", "yyyyMMddHHmmss")
        for (pattern in patterns) {
            try {
                val formatter = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val normalized = if (pattern.endsWith(" Z") && value.length >= 19) {
                    value.substring(0, 14) + " " + value.substring(15).trim()
                } else value
                return formatter.parse(normalized)?.time ?: 0L
            } catch (_: Exception) {
                // Try the next common XMLTV timestamp shape.
            }
        }
        return 0L
    }
}
