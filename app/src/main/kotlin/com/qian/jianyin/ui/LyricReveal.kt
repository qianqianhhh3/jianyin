package com.qian.jianyin

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 根据当前时间计算该行的高亮进度（0f..1f），基于字符数进行精确计算。
 * 无 WordTiming 时回退到线性插值。
 */
fun calculateLineProgress(line: LyricEntry, currentTimeMs: Long): Float {
    val start = line.startTimeMs
    val end = line.endTimeMs

    if (currentTimeMs <= start) return 0f
    if (currentTimeMs >= end) return 1f

    val words = line.words
    val totalChars = line.text.length
    if (words.isNullOrEmpty() || totalChars == 0) {
        // 没有逐字时间戳：整行一次性高亮，不做字符级推进
        return 1f
    }

    var completedChars = 0
    for (word in words) {
        val ws = word.startTimeMs
        val we = word.endTimeMs

        if (currentTimeMs < ws) {
            return completedChars.toFloat() / totalChars
        }

        if (currentTimeMs < we) {
            val wordDur = (we - ws).coerceAtLeast(1)
            val timeInWord = currentTimeMs - ws
            val partialProgress = timeInWord.toFloat() / wordDur
            val partialChars = partialProgress * word.charCount
            return ((completedChars + partialChars) / totalChars).coerceIn(0f, 1f)
        }

        completedChars += word.charCount
    }

    return 1f
}

/** 二分查找当前行索引 */
fun findCurrentLineIndex(lines: List<LyricEntry>, currentTimeMs: Long): Int {
    if (lines.isEmpty()) return -1
    var low = 0
    var high = lines.lastIndex
    var result = 0
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (lines[mid].startTimeMs <= currentTimeMs) {
            result = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return result
}

private const val TranslationAlignmentToleranceMs = 450L

internal fun matchTranslationsToLineIndices(
    lines: List<LyricEntry>,
    translations: List<LyricEntry>,
    toleranceMs: Long = TranslationAlignmentToleranceMs
): Map<Int, LyricEntry> {
    if (lines.isEmpty() || translations.isEmpty()) return emptyMap()

    val matchesByIndex = linkedMapOf<Int, LyricEntry>()
    var translationIndex = 0

    lines.forEachIndexed { lineIndex, line ->
        while (translationIndex < translations.size) {
            val translation = translations[translationIndex]
            val normalizedLineEnd = if (line.endTimeMs > line.startTimeMs) line.endTimeMs else line.startTimeMs + 1
            val currentDistanceMs = when {
                translation.startTimeMs < line.startTimeMs -> line.startTimeMs - translation.startTimeMs
                translation.startTimeMs >= normalizedLineEnd -> translation.startTimeMs - normalizedLineEnd + 1
                else -> 0L
            }
            val nextLine = lines.getOrNull(lineIndex + 1)
            val nextDistanceMs = nextLine?.let { next ->
                val normEnd = if (next.endTimeMs > next.startTimeMs) next.endTimeMs else next.startTimeMs + 1
                when {
                    translation.startTimeMs < next.startTimeMs -> next.startTimeMs - translation.startTimeMs
                    translation.startTimeMs >= normEnd -> translation.startTimeMs - normEnd + 1
                    else -> 0L
                }
            } ?: Long.MAX_VALUE

            if (translation.startTimeMs < line.startTimeMs && currentDistanceMs > toleranceMs) {
                translationIndex++
                continue
            }

            if (currentDistanceMs <= toleranceMs && currentDistanceMs <= nextDistanceMs) {
                matchesByIndex[lineIndex] = translation
                translationIndex++
            }
            break
        }
    }

    return matchesByIndex
}

internal fun findBestMatchingTranslation(
    translations: List<LyricEntry>,
    lineStartMs: Long,
    lineEndMs: Long,
    toleranceMs: Long = 1_500L
): LyricEntry? {
    if (translations.isEmpty()) return null

    val normalizedLineEnd = if (lineEndMs > lineStartMs) lineEndMs else lineStartMs + 1
    var bestOverlappingTranslation: LyricEntry? = null
    var bestOverlapMs = 0L
    var bestStartDeltaMs = Long.MAX_VALUE

    for (candidate in translations) {
        val candidateEndMs = if (candidate.endTimeMs > candidate.startTimeMs) candidate.endTimeMs else candidate.startTimeMs + 1
        val overlapMs = min(normalizedLineEnd, candidateEndMs) - max(lineStartMs, candidate.startTimeMs)
        if (overlapMs <= 0L) continue

        val startDeltaMs = abs(candidate.startTimeMs - lineStartMs)
        val shouldReplaceBest = overlapMs > bestOverlapMs ||
            (overlapMs == bestOverlapMs && startDeltaMs < bestStartDeltaMs) ||
            (overlapMs == bestOverlapMs && startDeltaMs == bestStartDeltaMs &&
                candidate.startTimeMs < (bestOverlappingTranslation?.startTimeMs ?: Long.MAX_VALUE))
        if (shouldReplaceBest) {
            bestOverlappingTranslation = candidate
            bestOverlapMs = overlapMs
            bestStartDeltaMs = startDeltaMs
        }
    }

    if (bestOverlappingTranslation != null) return bestOverlappingTranslation

    val nearestTranslation = translations.minWithOrNull(
        compareBy<LyricEntry> { abs(it.startTimeMs - lineStartMs) }.thenBy { it.startTimeMs }
    )
    return nearestTranslation?.takeIf { abs(it.startTimeMs - lineStartMs) <= toleranceMs }
}
