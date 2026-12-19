package com.nungil.core.walk

import com.nungil.contract.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NearbyPlacesTest {
    private val here = LatLon(41.3000, 69.2000)

    /** 0.001 degrees of latitude are 111 m. */
    private fun line(kind: String, north: Double, name: String = "", others: String = "") =
        "$kind\t${here.lat + north}\t${here.lon}\t$name\t$others"

    private fun places(vararg lines: String) =
        NearbyPlaces.parse((listOf("# 2026-12-19 © OpenStreetMap contributors, ODbL 1.0") + lines).joinToString("\n"))

    private fun NearbyPlaces.names(query: String, lang: Lang = Lang.EN) = find(listOf(query), here, lang).map { it.name }

    private val city = places(
        line("bus", 0.004, "Bozor", "Рынок"),
        line("bus", 0.001, "Yuridik universiteti", "Юридический университет"),
        line("bus", 0.0015, "Yuridik universiteti", "Юридический университет"),
        line("bus", 0.010, "Yuridik universiteti"),
        line("metro", 0.006, "Xalqlar doʻstligi", "Drujba Narodov|Дружба Народов"),
        line("metro", 0.011, "Xalqlar doʻstligi"),
        line("pharmacy", 0.003, "Shafran"),
        line("pharmacy", 0.0011),
        line("pharmacy", 0.0012),
        line("clinic", 0.002, "5-sonli Poliklinika", "Поликлиника № 5"),
        line("hospital", 0.005, "Sifat"),
    )

    // ---- what was asked

    @Test fun theNearestOfAKind() {
        for ((text, kind) in listOf(
            "nearest bus stop" to PlaceKind.BUS, "Find the nearest pharmacy." to PlaceKind.PHARMACY,
            "where is the closest metro station" to PlaceKind.METRO, "take me to the nearest hospital" to PlaceKind.HOSPITAL,
            "clinic near me" to PlaceKind.CLINIC, "가까운 약국" to PlaceKind.PHARMACY, "제일 가까운 버스 정류장" to PlaceKind.BUS,
            "근처 병원" to PlaceKind.HOSPITAL, "eng yaqin dorixona" to PlaceKind.PHARMACY, "eng yaqin bekat" to PlaceKind.BUS,
        )) assertEquals(text, PlaceQuery(kind, true, emptyList()), PlaceQuery.of(text))
    }

    @Test fun aKindWithAName() {
        assertEquals(PlaceQuery(PlaceKind.METRO, false, listOf("chorsu")), PlaceQuery.of("Chorsu metro"))
        assertEquals(PlaceQuery(PlaceKind.BUS, false, listOf("chorsu")), PlaceQuery.of("Chorsu bus stop"))
    }

    @Test fun otherWordsAreNoKind() {
        for (text in listOf("stop", "nearest chair", "Seoul Station", "business", "home")) assertNull(text, PlaceQuery.of(text).kind)
    }

    // ---- what is found

    @Test fun nearestFirstAndTheSameNameOnceWithin300Metres() {
        assertEquals(
            listOf("Yuridik universiteti bus stop", "Bozor bus stop", "Yuridik universiteti bus stop"),
            city.names("nearest bus stop"),
        )
        assertEquals(here.lat + 0.001, city.find(listOf("nearest bus stop"), here, Lang.EN).first().point.lat, 1e-9)
    }

    @Test fun entrancesOfOneStationAreOneStation() {
        assertEquals(listOf("Xalqlar doʻstligi metro station"), city.names("nearest metro"))
    }

    @Test fun placesWithoutANameAreCalledByTheirKindAndNextReachesTheSecond() {
        assertEquals(listOf("pharmacy", "pharmacy", "Shafran pharmacy"), city.names("nearest pharmacy"))
        assertEquals(listOf("약국", "약국", "Shafran 약국"), city.names("가까운 약국", Lang.KO))
    }

    @Test fun aNameThatSaysItsKindIsLeftAsItIs() {
        assertEquals(listOf("5-sonli Poliklinika"), city.names("nearest clinic"))
    }

    @Test fun oneNameInEverySpelling() {
        val want = "Xalqlar doʻstligi metro station"
        for (q in listOf("Xalqlar do'stligi", "xalqlar dostligi", "Xalqlar do‘stligi metro", "Халқлар дўстлиги", "Дружба народов", "Drujba"))
            assertEquals(q, listOf(want), city.names(q))
    }

    @Test fun theExactNameBeforeANearerLongerOne() {
        val p = places(line("bus", 0.001, "Bozor koʻchasi"), line("bus", 0.02, "Bozor"))
        assertEquals(listOf("Bozor bus stop", "Bozor koʻchasi bus stop"), p.names("Bozor"))
    }

    @Test fun aKindWordInsideANameStillFindsIt() {
        val p = places(line("bus", 0.001, "Poliklinika 7"))
        assertEquals(listOf("Poliklinika 7 bus stop"), p.names("poliklinika 7"))
    }

    @Test fun laterGuessesAreTriedWhenTheFirstFindsNothing() {
        assertEquals("Bozor bus stop", city.find(listOf("Bosun", "Bozor"), here, Lang.EN).first().name)
    }

    @Test fun aNameThatOnlySoundsTheSame() {
        assertTrue(city.find(listOf("Shafron"), here, Lang.EN).isEmpty())
        val p = places(line("metro", 0.001, "Mashinasozlar"))
        assertEquals(listOf("Mashinasozlar metro station"), p.soundsLike(listOf("Machine a sozlar", "Mashina suzler"), here, Lang.EN).map { it.name })
        assertTrue("too few sounds to tell", city.soundsLike(listOf("so"), here, Lang.EN).isEmpty())
    }

    @Test fun aPointOnTheRoadIsKnownAsOne() {
        val p = places(line("bus", 0.001, "A") + "\troad", line("bus", 0.002, "B"))
        assertEquals(listOf(true, false), p.find(listOf("nearest bus stop"), here, Lang.EN).map { it.onRoad })
    }

    @Test fun nothingFarAway() {
        val seoul = LatLon(37.5665, 126.9780)
        assertTrue(city.find(listOf("nearest bus stop"), seoul, Lang.EN).isEmpty())
        assertTrue(city.find(listOf("Bozor"), seoul, Lang.EN).isEmpty())
        assertTrue(city.names(seoul, 10).isEmpty())
    }

    @Test fun nothingFoundForWordsThatAreNoPlace() {
        for (q in listOf("", "  ", "?!", "a", "Seoul Station")) assertTrue(q, city.find(listOf(q), here, Lang.EN).isEmpty())
    }

    @Test fun aDamagedFileIsReadAsFarAsItGoes() {
        assertTrue(NearbyPlaces.parse("").find(listOf("nearest bus stop"), here, Lang.EN).isEmpty())
        assertEquals("", NearbyPlaces.parse("").date)
        val p = places("bus\tx\ty\tBad", "boat\t41.3\t69.2\tBad", "bus\t41.3", line("bus", 0.001, "Good"))
        assertEquals(listOf("Good bus stop"), p.names("nearest bus stop"))
    }

    @Test fun namesForTheRecognizerNearestFirst() {
        assertEquals(listOf("Yuridik universiteti", "Bozor"), city.names(here, 2))
    }

    // ---- the file in the app

    @Test fun theRealFile() {
        val real = NearbyPlaces.parse(File("src/main/assets/places.tsv").readText())
        assertTrue(real.date, Regex("""20\d\d-\d\d-\d\d""").matches(real.date))
        val chorsu = LatLon(41.3265, 69.2345)
        for (kind in listOf("bus stop", "metro", "pharmacy", "clinic", "hospital")) {
            val found = real.find(listOf("nearest $kind"), chorsu, Lang.EN)
            assertFalse(kind, found.isEmpty())
            assertTrue(kind, Beacon.distanceMetres(chorsu, found.first().point) < 2_000)
        }
        assertEquals("Chorsu metro station", real.find(listOf("Chorsu metro"), chorsu, Lang.EN).first().name)
        assertEquals("Chorsu metro station", real.find(listOf("nearest metro"), chorsu, Lang.EN).first().name)
    }
}
