package com.nungil.reader

import com.nungil.core.transport.BusRoute
import com.nungil.core.transport.BusRoutes
import com.nungil.core.walk.PlaceText

/**
 * The route number of the bus in view, from what OCR read (pure Kotlin). Only numbers of the official list count, on a
 * line of their own or before a word of that route's name, so a number plate or a phone number on the side is no route.
 * Use from one thread; call once per read.
 */
class BusSpotter(private val routes: BusRoutes, private val repeatMs: Long = REPEAT_MS) {
    private val last = ArrayDeque<String?>()
    private val saidAt = HashMap<String, Long>()

    /** The bus to say now, or null: read in [AGREE] of the last [READS] reads and not said within [repeatMs]. */
    fun see(lines: List<SeenLine>, nowMs: Long): BusRoute? {
        val seen = lines.filter { it.confidence >= ReaderPolicy.MIN_CONFIDENCE && it.height * it.frameHeight >= ReaderPolicy.MIN_HEIGHT_PX }
            .mapNotNull { line -> routeOf(line.text)?.let { it to line.height } }
            .maxByOrNull { it.second }?.first
        last += seen?.number
        if (last.size > READS) last.removeFirst()
        if (seen == null || last.count { it == seen.number } < AGREE) return null
        // "12" of "112" with the first digit lost: the longer number just read is the better one.
        if (last.any { it != null && it.length > seen.number.length && seen.number in it }) return null
        saidAt[seen.number]?.let { if (nowMs - it < repeatMs) return null }
        saidAt[seen.number] = nowMs
        return seen
    }

    private fun routeOf(text: String): BusRoute? {
        val m = LINE.matchEntire(text.trim()) ?: return null
        val route = routes.find(m.groupValues[1] + m.groupValues[2]) ?: return null
        val rest = PlaceText.words(m.groupValues[3]).filter { it.length >= MIN_WORD }
        if (m.groupValues[3].isBlank()) return route
        val names = PlaceText.words("${route.uzbek} ${route.from} ${route.to}")
        return route.takeIf { rest.any { it in names } }
    }

    companion object {
        const val REPEAT_MS = 20_000L
        const val READS = 3
        const val AGREE = 2
        private const val MIN_WORD = 4

        /** "12", "№ 12", "13T", "12 Qo'yliq - Qushbegi": the number, the T, the rest. */
        private val LINE = Regex("""(?:№|N[o°º]?\.?)?\s*([1-9]\d{0,2})\s?([TТ])?(?:[\s.:|\-–—]+(.*))?""")
    }
}
