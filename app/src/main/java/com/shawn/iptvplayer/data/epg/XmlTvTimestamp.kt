package com.shawn.iptvplayer.data.epg

import java.text.ParsePosition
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
            val formatter = SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val normalized = if (pattern.endsWith(" Z") && value.length >= 19) {
                value.substring(0, 14) + " " + value.substring(15).trim()
            } else value
            val position = ParsePosition(0)
            val parsed = formatter.parse(normalized, position)
            // SimpleDateFormat.parse(String) accepts valid prefixes. XMLTV values
            // must be consumed in full or malformed suffixes can become false dates.
            if (parsed != null && position.errorIndex < 0 && position.index == normalized.length) {
                return parsed.time
            }
        }
        return 0L
    }
}
