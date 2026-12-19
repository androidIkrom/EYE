package com.nungil.core.lang

import com.nungil.contract.DirectionStyle
import com.nungil.contract.Lang
import com.nungil.contract.SettingChange
import com.nungil.core.items.ItemLook
import com.nungil.core.items.ItemPhrases
import com.nungil.core.items.ItemShape
import com.nungil.core.items.ItemStep
import com.nungil.core.people.EnrollPhrases
import com.nungil.core.people.Pose
import com.nungil.core.people.PoseHint
import com.nungil.core.scan.ColorName
import com.nungil.core.scan.ObjectSummary
import com.nungil.core.scan.SummaryBuilder
import com.nungil.core.search.SearchPhrases
import com.nungil.core.transport.BusAsk
import com.nungil.core.transport.BusHours
import com.nungil.core.transport.BusPhrases
import com.nungil.core.transport.BusRoute
import com.nungil.core.ui.Bearings
import com.nungil.core.ui.OnboardingText
import com.nungil.core.ui.Phrase
import com.nungil.core.ui.SettingPhrases
import com.nungil.core.ui.ShellPhrases
import com.nungil.core.walk.FloorChange
import com.nungil.core.walk.GoState
import com.nungil.core.walk.GroundKind
import com.nungil.core.walk.LatLon
import com.nungil.core.walk.ObstacleName
import com.nungil.core.walk.PlaceKind
import com.nungil.core.walk.RoutePhrases
import com.nungil.core.walk.RouteStep
import com.nungil.core.walk.Side
import com.nungil.core.walk.WalkPhrases
import com.nungil.core.walk.Zone
import com.nungil.core.weather.Clock
import com.nungil.core.weather.Today
import com.nungil.core.weather.WeatherPhrases
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UzbekPhrasesTest {
    private val uz = Lang.UZ
    private val words = DirectionStyle.WORDS

    @Test fun languageTags() {
        for (tag in listOf("uz", "uz-UZ", "uz-Latn-UZ", "uz_UZ")) assertEquals(tag, uz, Lang.fromTag(tag))
        assertEquals(Lang.EN, Lang.fromTag("ru-RU"))
    }

    @Test fun endings() {
        assertEquals("Chorsuga", Uz.ga("Chorsu"))
        assertEquals("Do‘stlikka", Uz.ga("Do‘stlik"))
        assertEquals("Qo‘yliqqa", Uz.ga("Qo‘yliq"))
        assertEquals("1 kilometr 200 metr", Uz.kilometres(1.2))
        assertEquals("3 kilometr", Uz.kilometres(3.0))
        assertEquals("2 metr", Uz.centimetres(200))
    }

    /** The warnings a user's safety depends on, word for word. */
    @Test fun walking() {
        assertEquals("Devor oldinda, 3 qadam.", WalkPhrases.wall(Zone.AHEAD, 2.1f, 0.7f, words, uz))
        assertEquals("To‘siq chapda, 2 metr.", WalkPhrases.wall(Zone.LEFT, 2f, null, words, uz))
        assertEquals("Pastga tushadigan zina, 3 qadamdan keyin.", WalkPhrases.floor(FloorChange.STAIRS_DOWN, 2.1f, 0.7f, uz))
        assertEquals("Pastga tushish, juda yaqin.", WalkPhrases.floor(FloorChange.DROP, 0.3f, 0.7f, uz))
        assertEquals("Yuqoriga pog‘ona, 2 metrdan keyin.", WalkPhrases.floor(FloorChange.STEP_UP, 2f, null, uz))
        assertEquals("Mashina o‘ngda, 4 metr.", WalkPhrases.hazard("car", Zone.RIGHT, 4f, null, words, uz))
        assertEquals("Oldinda panjara.", WalkPhrases.obstacle("fence", "울타리", uz))
        assertEquals("Oldinda to‘siq.", WalkPhrases.obstacle(ObstacleName.OBSTACLE_EN, "장애물", uz))
        assertEquals("Chorsu, 1 kilometr 200 metr, soat 3 yo‘nalishida.", WalkPhrases.beacon("Chorsu", 1200.0, 3, uz))
        for (kind in GroundKind.entries) clean(WalkPhrases.ground(kind, uz))
    }

    @Test fun route() {
        val right = RouteStep("Turn right", 1, 100f, LatLon(0.0, 0.0), 0)
        assertEquals("50 metrdan keyin o‘ngga buriling.", RoutePhrases.prepare(right, 50f, null, uz))
        assertEquals("Hozir o‘ngga buriling.", RoutePhrases.turn(right, uz))
        assertEquals("Yetib keldingiz: Chorsu metro bekati, chap tomoningizda.", RoutePhrases.arrived("Chorsu metro bekati", uz, Side.LEFT))
        assertEquals("50 metr qoldi: Chorsu, o‘ng tomoningizda.", RoutePhrases.approach("Chorsu", 50f, Side.RIGHT, uz))
        val state = GoState(LatLon(0.0, 0.0), RoutePhrases.typePhrase(1, uz), 80f, 300f)
        assertEquals("Keyingisi: 80 metrdan keyin o‘ngga buriling.", RoutePhrases.next(state, "Chorsu", uz))
        assertEquals("Soat 3 yo‘nalishida yuring.", RoutePhrases.goClock(3, uz))
        assertEquals("taxminan 1 soat 5 daqiqa", RoutePhrases.timeLeft(3900f, uz))
        assertEquals("Chorsu, 400 metr. Borish uchun ha deng, boshqasi uchun keyingisi deng.", RoutePhrases.confirm("Chorsu", 400.0, uz, more = true))
        assertEquals("Chorsuga olib boraman, 400 metr.", RoutePhrases.started("Chorsu", 400f, uz))
        assertEquals("Siz turgan ko‘cha: Navoiy ko‘chasi, Chorsu yaqinida.", RoutePhrases.whereAmI("Navoiy ko‘chasi", "Chorsu", uz))
        for (type in 0..14) clean(RoutePhrases.typePhrase(type, uz))
    }

    @Test fun places() {
        assertEquals("metro bekati", PlaceKind.METRO.label(uz))
        assertEquals("dorixonasi", PlaceKind.PHARMACY.labelAfterName(uz))
    }

    @Test fun scanning() {
        val chairs = ObjectSummary("chair", 3, ColorName.BLUE, 0f)
        val laptop = ObjectSummary("laptop", 1, ColorName.BLACK, 90f)
        assertEquals(
            "Atrofingizda: oldinda 3 ta ko‘k stul; o‘ngda noutbuk.",
            SummaryBuilder.fullSummary(listOf(chairs, laptop), 100, uz, words),
        )
        assertEquals("3 ta stul oldinda", SummaryBuilder.livePhrase(chairs, uz, words))
        assertEquals("soat 3 yo‘nalishida", Bearings.say(90f, DirectionStyle.CLOCK, uz))
        assertEquals("orqangizda", Bearings.say(180f, words, uz))
        assertEquals("stul", LabelNames.name("chair", uz))
        assertEquals("sports ball", LabelNames.labelForUzbek("top"))
        for (zone in com.nungil.core.search.Zone.entries) clean(SearchPhrases.where("Sumka", zone, words, uz))
    }

    @Test fun learning() {
        for (step in ItemStep.entries) clean(ItemPhrases.prompt(step, uz))
        for (pose in Pose.entries) {
            clean(EnrollPhrases.prompt(pose, uz))
            for (hint in PoseHint.entries) clean(EnrollPhrases.hint(hint, pose, uz))
        }
        assertEquals(
            "U qora, dumaloq, eni taxminan 10 santimetr, taxminan 1 metr 50 santimetr narida. Shumi?",
            ItemPhrases.ask(ItemLook(ColorName.BLACK, ItemShape.ROUND, 10, 10, 150), uz),
        )
        assertEquals("Tayyor. Kalitni eslab qoldim.", ItemPhrases.done("Kalit", uz))
    }

    @Test fun timeAndWeather() {
        assertEquals("Hozir soat 14 dan 5 daqiqa o‘tdi.", Clock.timeSpoken(14, 5, uz))
        assertEquals("Hozir soat 9.", Clock.timeSpoken(9, 0, uz))
        assertEquals("09:05", Clock.timeLabel(9, 5, false, uz))
        assertEquals("19-dekabr, shanba.", Clock.dateSpoken(12, 19, 6, uz))
        assertEquals("Sha, 19-dek", Clock.dateLabel(12, 19, 6, uz))
        assertEquals(
            "Bugun: hozir minus 3 daraja, ochiq. Eng yuqori 2, eng past minus 5 daraja. Yog‘ingarchilik ehtimoli 10 foiz.",
            WeatherPhrases.spoken(Today(-3, 0, 2, -5, 10), uz),
        )
    }

    @Test fun bus() {
        val hours = BusHours(5 * 60 + 35, 21 * 60 + 55)
        val route = BusRoute("12", "Koylik", "Chorsu", "Qo‘yliq - Chorsu", hours, hours, hours, "11-13")
        assertEquals(
            "Toshkentdagi 12-avtobus, Qo‘yliq - Chorsu. Jadvalga ko‘ra bugun soat 5:35dan 21:55gacha, har 11-13 daqiqada yuradi.",
            BusPhrases.answer(route, BusAsk.About.ALL, 1, 12 * 60, uz),
        )
        clean(BusPhrases.answer(route, BusAsk.About.LAST, 1, 23 * 60, uz))
        clean(BusPhrases.answer(route, BusAsk.About.FIRST, 1, 4 * 60, uz))
        clean(BusPhrases.answer(route, BusAsk.About.OFTEN, 1, 4 * 60, uz))
        clean(BusPhrases.unknown("999", uz))
        assertEquals("Toshkent yo‘nalishlarining rasmiy ro‘yxatida 13 T raqamli avtobus yo‘q.", BusPhrases.unknown("13T", uz))
    }

    @Test fun shell() {
        for (phrase in Phrase.entries) clean(ShellPhrases.text(phrase, uz))
        clean(OnboardingText.intro(uz))
        assertEquals("Yuqori kontrast yoqildi.", SettingPhrases.done(SettingChange.HighContrast(true), uz))
        assertEquals("Ranglarni aytish o‘chirildi.", SettingPhrases.done(SettingChange.Colors(false), uz))
    }

    /** Uzbek is Latin, with one kind of apostrophe in o‘ and g‘, and no word of the other languages. */
    private fun clean(text: String) {
        assertTrue(text, text.isNotBlank())
        assertTrue(text, text.none { it in '가'..'힣' || it in "'ʻʼ`" })
        val english = setOf("the", "and", "is", "your", "you", "to", "of", "ahead", "left", "right", "say")
        assertEquals(text, emptySet<String>(), text.lowercase().split(Regex("[^a-z‘’]+")).toSet() intersect english)
    }
}
