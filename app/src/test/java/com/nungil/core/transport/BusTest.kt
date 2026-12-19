package com.nungil.core.transport

import com.nungil.contract.Lang
import com.nungil.core.transport.BusAsk.About
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BusTest {
    private val line = "12\tKoylik Dehkan Bazaar\tKushbegi District\tQo‘yliq dehqon bozori Qushbegi mavzesi\t05:15-22:56\t06:00-22:24\t06:00-22:13\t11-13"
    private val routes = BusRoutes.parse("# 2026-10-28 data.egov.uz 1-003-0013\n$line\n13Т\tA\tB\tC\t05:00-21:00\t05:00-21:00\t05:00-21:00\t10")
    private val twelve = routes.find("12")!!

    private fun ask(vararg phrases: Pair<String, BusAsk?>) = phrases.forEach { (text, want) -> assertEquals(text, want, BusAsk.of(text)) }

    @Test fun questionsAboutABus() = ask(
        "bus 12" to BusAsk.Route("12", About.ALL),
        "When does bus 12 run?" to BusAsk.Route("12", About.ALL),
        "the 12 bus" to BusAsk.Route("12", About.ALL),
        "Last bus 12" to BusAsk.Route("12", About.LAST),
        "when does bus number 12 stop running" to BusAsk.Route("12", About.LAST),
        "what time is the first bus 12" to BusAsk.Route("12", About.FIRST),
        "how often is bus 12" to BusAsk.Route("12", About.OFTEN),
        "when is the next bus 12" to BusAsk.Route("12", About.OFTEN),
        "where does bus 12 go" to BusAsk.Route("12", About.WHERE),
        "where does bus 12 stop" to BusAsk.Route("12", About.WHERE),
        "bus 13t" to BusAsk.Route("13T", About.ALL),
        "12-avtobus" to BusAsk.Route("12", About.ALL),
    )

    @Test fun numbersWrittenAsWords() = ask(
        "bus twelve" to BusAsk.Route("12", About.ALL),
        "last bus twenty six" to BusAsk.Route("26", About.LAST),
        "bus one hundred and one" to BusAsk.Route("101", About.ALL),
        "bus ninety" to BusAsk.Route("90", About.ALL),
    )

    @Test fun korean() = ask(
        "12번 버스" to BusAsk.Route("12", About.ALL),
        "12번 버스 막차 몇 시야" to BusAsk.Route("12", About.LAST),
        "12번 버스 첫차" to BusAsk.Route("12", About.FIRST),
        "12번 버스 얼마나 자주 와" to BusAsk.Route("12", About.OFTEN),
        "12번 버스 어디 가" to BusAsk.Route("12", About.WHERE),
        "이거 몇 번 버스야" to BusAsk.Look,
        "가까운 버스 정류장" to null,
    )

    @Test fun whichBusIsThis() = ask(
        "Which bus is this?" to BusAsk.Look,
        "what bus is it" to BusAsk.Look,
        "what's the bus number" to BusAsk.Look,
        "read the bus number" to BusAsk.Look,
    )

    @Test fun otherPhrasesAreNotForTheBus() = ask(
        "bus stop" to null, "nearest bus stop" to null, "bus stop 12" to null, "find my bus card" to null, "bus" to null,
        "what time is it" to null, "take me to bus 12" to null, "12" to null, "the second one" to null, "bus 12 or 15" to null,
        "bus 2026" to null, "what is this" to null, "read text" to null, "" to null,
    )

    @Test fun theAnswerForToday() {
        assertEquals(
            "Tashkent bus 12, Koylik Dehkan Bazaar to Kushbegi District. By the timetable it runs today from 5:15 AM to 10:56 PM, every 11 to 13 minutes.",
            BusPhrases.answer(twelve, About.ALL, 1, 12 * 60, Lang.EN),
        )
        assertEquals("By the timetable, Tashkent bus 12 runs today until 10:24 PM.", BusPhrases.answer(twelve, About.LAST, 6, 720, Lang.EN))
        assertEquals("By the timetable, Tashkent bus 12 runs today until 10:13 PM.", BusPhrases.answer(twelve, About.LAST, 7, 720, Lang.EN))
        assertTrue(BusPhrases.answer(twelve, About.OFTEN, 1, 720, Lang.EN).contains("I can't tell where it is now."))
    }

    @Test fun beforeTheFirstAndAfterTheLast() {
        assertTrue(BusPhrases.answer(twelve, About.ALL, 1, 5 * 60 + 14, Lang.EN).endsWith("It has not started yet."))
        assertTrue(BusPhrases.answer(twelve, About.ALL, 1, 5 * 60 + 15, Lang.EN).endsWith("minutes."))
        assertTrue(BusPhrases.answer(twelve, About.LAST, 1, 23 * 60, Lang.EN).endsWith("It has finished for today."))
    }

    @Test fun theCyrillicTIsTheSameRoute() {
        assertNotNull(routes.find("13T"))
        assertNotNull(routes.find("13т"))
        assertEquals("Bus 13 T, A to B.", BusPhrases.name(routes.find("13T")!!, Lang.EN))
    }

    @Test fun aDamagedFileIsReadAsFarAsItGoes() {
        assertEquals(0, BusRoutes.parse("").size)
        assertEquals(1, BusRoutes.parse("x\n$line\n12\tA\n14\tA\tB\tC\tall day\t05:00-21:00\t05:00-21:00\t10").size)
        assertNull(routes.find("200"))
    }

    @Test fun theRealFile() {
        val real = BusRoutes.parse(File("src/main/assets/bus_routes.tsv").readText())
        assertTrue("${real.size}", real.size >= 150)
        assertTrue(real.date, Regex("""20\d\d-\d\d-\d\d""").matches(real.date))
        assertEquals("Kushbegi District", real.find("12")!!.to)
        assertEquals("Quruvchilar Metro Station", real.find("126")!!.to)
    }
}
