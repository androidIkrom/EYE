package com.nungil.reader

import com.nungil.core.transport.BusRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BusSpotterTest {
    private fun row(n: String, uzbek: String = "Chorsu metrosi") = "$n\tA\tB\t$uzbek\t05:00-21:00\t05:00-21:00\t05:00-21:00\t10"
    private val spotter = BusSpotter(
        BusRoutes.parse(listOf(row("12", "Qo‘yliq dehqon bozori Qushbegi mavzesi"), row("2"), row("112"), row("13T"), row("45")).joinToString("\n")),
    )

    private fun line(text: String, height: Float = 0.1f, confidence: Float = 0.9f) = SeenLine(text, confidence, height, 0.5f, 0.5f)
    private var now = 0L
    private fun see(vararg lines: SeenLine): String? = spotter.see(lines.toList(), now.also { now += 600 })?.number

    @Test fun aNumberReadTwiceIsSaidOnce() {
        assertNull(see(line("12")))
        assertEquals("12", see(line("12")))
        assertNull("not again", see(line("12")))
        now += BusSpotter.REPEAT_MS
        assertEquals("12", see(line("12")))
    }

    @Test fun oneReadMayMiss() {
        assertNull(see(line("13T")))
        assertNull(see())
        assertEquals("13T", see(line("13 Т")))
    }

    @Test fun theNumberBeforeTheNameOfItsRoute() {
        see(line("12 Qo'yliq - Qushbegi"))
        assertEquals("12", see(line("12 Qo'yliq - Qushbegi")))
    }

    @Test fun otherNumbersAreNoRoute() {
        for (text in listOf("01 A 123 BC", "71 202-05-01", "12 months warranty", "200", "012", "12:45", "1234", "Bus", ""))
            repeat(3) { assertNull(text, see(line(text))) }
    }

    @Test fun theBiggestNumberWins() {
        see(line("45", 0.02f), line("12", 0.1f))
        assertEquals("12", see(line("45", 0.02f), line("12", 0.1f)))
    }

    @Test fun aNumberThatLostADigitWaits() {
        see(line("112"))
        see(line("12"))
        assertNull("112 was just read", see(line("12")))
        assertEquals("12", see(line("12")))
    }

    @Test fun anUnsureReadDoesNotCount() {
        repeat(3) { assertNull(see(line("12", confidence = 0.2f))) }
    }
}
