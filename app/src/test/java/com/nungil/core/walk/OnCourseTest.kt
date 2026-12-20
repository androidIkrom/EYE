package com.nungil.core.walk

import com.nungil.contract.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnCourseTest {
    @Test fun ticksWhenThePhoneComesToPointAlongTheWay() {
        val c = OnCourse()
        assertFalse(c.update(90f))
        assertFalse(c.update(30f))
        assertTrue(c.update(10f))
        assertFalse("still on it", c.update(5f))
    }

    @Test fun aSwayingHandDoesNotTickAgain() {
        val c = OnCourse()
        assertTrue(c.update(0f))
        for (d in listOf(20f, 5f, -30f, -10f, 39f, 0f)) assertFalse("$d", c.update(d))
        assertFalse(c.update(-60f))
        assertTrue(c.update(-15f))
    }

    @Test fun recentDestinations() {
        val here = LatLon(41.3, 69.2)
        fun p(name: String, north: Double = 0.0) = Place(name, LatLon(here.lat + north, here.lon))
        val two = PlacesCodec.recent(listOf(p("Chorsu"), p("uy")), p("uy"))
        assertEquals(listOf("uy", "Chorsu"), two.map { it.name })
        // Another bus stop without a name is another place.
        assertEquals(2, PlacesCodec.recent(listOf(p("avtobus bekati")), p("avtobus bekati", 0.01)).size)
        assertEquals(PlacesCodec.MAX_RECENT, (1..9).fold(emptyList<Place>()) { l, i -> PlacesCodec.recent(l, p("p$i", i / 10.0)) }.size)
    }

    @Test fun aPlaceOnTheRoadIsStillOnItAfterSaving() {
        val places = listOf(Place("bekat", LatLon(41.0, 69.0), onRoad = true), Place("uy", LatLon(41.5, 69.5)))
        assertEquals(places, PlacesCodec.decode(PlacesCodec.encode(places)))
        assertEquals(listOf("bekat"), PlacesCodec.remove(places, "Uy").map { it.name })
    }

    @Test fun nearestOfEachKindIsACommand() {
        for (kind in PlaceKind.entries) for (lang in Lang.entries) {
            val q = PlaceQuery.of(kind.nearest(lang))
            assertEquals(kind.nearest(lang), kind, q.kind)
            assertTrue(kind.nearest(lang), q.isCommand)
        }
    }
}
