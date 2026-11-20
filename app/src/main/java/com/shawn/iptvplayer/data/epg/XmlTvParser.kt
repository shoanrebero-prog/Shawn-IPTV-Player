package com.shawn.iptvplayer.data.epg

import android.util.Xml
import com.shawn.iptvplayer.data.local.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Streaming XMLTV parser. It keeps memory usage bounded for large guide files.
 * XMLTV timestamps are stored as UTC epoch milliseconds.
 */
object XmlTvParser {
    fun parse(input: InputStream, profileId: String): List<EpgProgramEntity> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        val channels = mutableMapOf<String, String>()
        val programs = mutableListOf<EpgProgramEntity>()
        var event = parser.eventType
        var currentChannelId = ""
        var currentStart = 0L
        var currentStop = 0L
        var title = ""
        var description = ""
        var category = ""
        var textTarget = ""

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "channel" -> currentChannelId = parser.getAttributeValue(null, "id").orEmpty()
                    "programme" -> {
                        currentChannelId = parser.getAttributeValue(null, "channel").orEmpty()
                        currentStart = parseXmlTvTime(parser.getAttributeValue(null, "start").orEmpty())
                        currentStop = parseXmlTvTime(parser.getAttributeValue(null, "stop").orEmpty())
                        title = ""
                        description = ""
                        category = ""
                    }
                    "display-name" -> textTarget = "display-name"
                    "title" -> textTarget = "title"
                    "desc" -> textTarget = "desc"
                    "category" -> textTarget = "category"
                }
                XmlPullParser.TEXT -> {
                    val value = parser.text?.trim().orEmpty()
                    when (textTarget) {
                        "display-name" -> if (currentChannelId.isNotBlank() && value.isNotBlank()) {
                            channels[currentChannelId] = value
                        }
                        "title" -> if (title.isBlank()) title = value
                        "desc" -> if (description.isBlank()) description = value
                        "category" -> if (category.isBlank()) category = value
                    }
                }
                XmlPullParser.END_TAG -> when (parser.name) {
                    "display-name", "title", "desc", "category" -> textTarget = ""
                    "channel" -> currentChannelId = ""
                    "programme" -> {
                        if (currentChannelId.isNotBlank() && currentStart > 0L &&
                            currentStop > currentStart && title.isNotBlank()
                        ) {
                            programs += EpgProgramEntity(
                                profileId = profileId,
                                channelId = currentChannelId,
                                channelName = channels[currentChannelId].orEmpty(),
                                startTimeUtc = currentStart,
                                endTimeUtc = currentStop,
                                title = title,
                                description = description,
                                category = category
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return programs
    }

    private fun parseXmlTvTime(raw: String): Long {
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
