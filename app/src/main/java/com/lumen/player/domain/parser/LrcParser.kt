package com.lumen.player.domain.parser

import com.lumen.player.domain.model.LyricsDocument
import com.lumen.player.domain.model.LyricsLine
import com.lumen.player.domain.model.WordToken

object LrcParser {

    private val lineTimeRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val wordTimeRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")
    private val offsetRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    fun parse(
        mediaId: String,
        rawLrc: String?,
        translatedLrc: String? = null,
        source: String,
        persistedOffsetMs: Long = 0L
    ): LyricsDocument {
        if (rawLrc.isNullOrBlank()) {
            return LyricsDocument(
                mediaId = mediaId,
                lines = emptyList(),
                isSynced = false,
                source = source,
                offsetMs = persistedOffsetMs,
                rawLrc = ""
            )
        }

        val embeddedOffset = offsetRegex.find(rawLrc)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val parsedPrimary = parseSingleStream(rawLrc)

        if (parsedPrimary.isEmpty()) {
            val plainLines = rawLrc.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("[") }
                .mapIndexed { idx, line ->
                    LyricsLine(startTimeMs = idx * 3000L, text = line)
                }
            return LyricsDocument(
                mediaId = mediaId,
                lines = plainLines,
                isSynced = false,
                source = source,
                offsetMs = persistedOffsetMs + embeddedOffset,
                rawLrc = rawLrc
            )
        }

        val translationMap = if (!translatedLrc.isNullOrBlank()) {
            parseSingleStream(translatedLrc)
                .groupBy { it.startTimeMs / 100L } // 100ms bucket for alignment
                .mapValues { (_, list) -> list.firstOrNull()?.text }
        } else {
            emptyMap()
        }

        // Merge same-timestamp bilingual lines or attach translation map
        val mergedLines = mergeSameTimestampLines(parsedPrimary, translationMap)

        return LyricsDocument(
            mediaId = mediaId,
            lines = mergedLines,
            isSynced = true,
            source = source,
            offsetMs = persistedOffsetMs + embeddedOffset,
            rawLrc = rawLrc
        )
    }

    private fun parseSingleStream(content: String): List<LyricsLine> {
        val result = mutableListOf<LyricsLine>()
        for (rawLine in content.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            val timeMatches = lineTimeRegex.findAll(trimmed).toList()
            if (timeMatches.isEmpty()) continue

            val textStartIdx = timeMatches.last().range.last + 1
            val rawBody = trimmed.substring(textStartIdx).trim()
            if (rawBody.isEmpty()) continue

            val wordTokens = parseWordTokens(rawBody)
            val cleanText = if (wordTokens.isNotEmpty()) {
                wordTokens.joinToString("") { it.text }.trim()
            } else {
                rawBody.replace(wordTimeRegex, "").trim()
            }
            if (cleanText.isEmpty()) continue

            for (match in timeMatches) {
                val timeMs = toMillis(
                    match.groupValues[1],
                    match.groupValues[2],
                    match.groupValues[3]
                )
                result += LyricsLine(
                    startTimeMs = timeMs,
                    text = cleanText,
                    wordTokens = wordTokens
                )
            }
        }
        return result.sortedBy { it.startTimeMs }
    }

    private fun parseWordTokens(body: String): List<WordToken> {
        val matches = wordTimeRegex.findAll(body).toList()
        if (matches.isEmpty()) return emptyList()
        val tokens = mutableListOf<WordToken>()
        for (i in matches.indices) {
            val current = matches[i]
            val startMs = toMillis(current.groupValues[1], current.groupValues[2], current.groupValues[3])
            val textStart = current.range.last + 1
            val textEnd = if (i + 1 < matches.size) matches[i + 1].range.first else body.length
            val endMs = if (i + 1 < matches.size) {
                val next = matches[i + 1]
                toMillis(next.groupValues[1], next.groupValues[2], next.groupValues[3])
            } else {
                startMs + 450L
            }
            val seg = body.substring(textStart, textEnd)
            if (seg.isNotEmpty()) {
                tokens += WordToken(startTimeMs = startMs, endTimeMs = maxOf(endMs, startMs + 120L), text = seg)
            }
        }
        return tokens
    }

    private fun mergeSameTimestampLines(
        lines: List<LyricsLine>,
        translationMap: Map<Long, String?>
    ): List<LyricsLine> {
        val grouped = mutableListOf<LyricsLine>()
        var i = 0
        while (i < lines.size) {
            val curr = lines[i]
            val next = lines.getOrNull(i + 1)
            if (next != null && kotlin.math.abs(next.startTimeMs - curr.startTimeMs) <= 80L && next.text != curr.text) {
                grouped += curr.copy(translation = next.text)
                i += 2
            } else {
                val bucket = curr.startTimeMs / 100L
                val trans = translationMap[bucket]
                    ?: translationMap[bucket - 1]
                    ?: translationMap[bucket + 1]
                grouped += if (!trans.isNullOrBlank() && trans != curr.text) {
                    curr.copy(translation = trans)
                } else {
                    curr
                }
                i += 1
            }
        }
        return grouped
    }

    private fun toMillis(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val fracMs = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return min * 60_000L + sec * 1_000L + fracMs
    }

    fun findActiveLineIndex(document: LyricsDocument, positionMs: Long): Int {
        if (!document.isSynced || document.lines.isEmpty()) return -1
        val adjustedPos = positionMs - document.offsetMs
        var low = 0
        var high = document.lines.lastIndex
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (document.lines[mid].startTimeMs <= adjustedPos) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }
}
