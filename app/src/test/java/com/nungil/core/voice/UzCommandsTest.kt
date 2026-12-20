package com.nungil.core.voice

import com.nungil.core.devices.DeviceAsk
import com.nungil.core.lang.Uz
import com.nungil.contract.Dest
import com.nungil.contract.ItemKind
import com.nungil.contract.Lang
import com.nungil.contract.ScanMode
import com.nungil.contract.VoiceCommand
import com.nungil.core.search.SearchResolver
import com.nungil.core.transport.BusAsk
import com.nungil.core.ui.HelpAnswer
import com.nungil.core.ui.SpeechStop
import com.nungil.core.walk.GoAnswer
import com.nungil.core.walk.GoQuestion
import com.nungil.core.walk.PlaceNames
import com.nungil.core.walk.WalkCommand
import com.nungil.core.walk.WalkCommands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UzCommandsTest {
    private fun parse(uzbek: String) = VoiceCommandParser.parse(UzCommands.english(uzbek))
    private fun walk(uzbek: String) = WalkCommands.parse(UzCommands.english(uzbek))
    private fun bus(uzbek: String) = BusAsk.of(UzCommands.english(uzbek))

    @Test fun screens() {
        assertEquals(VoiceCommand.Go(Dest.Scan(ScanMode.FULL)), parse("atrofga qara"))
        assertEquals(VoiceCommand.Go(Dest.Scan(ScanMode.LIVE)), parse("Jonli skaner"))
        assertEquals(VoiceCommand.Go(Dest.Walk), parse("yurish rejimi"))
        assertEquals(VoiceCommand.Go(Dest.Settings), parse("sozlamalar"))
        assertEquals(VoiceCommand.Go(Dest.Settings), parse("sozlamalarga bor"))
        assertEquals(VoiceCommand.Go(Dest.Saved(null)), parse("saqlanganlar"))
        assertEquals(VoiceCommand.Go(Dest.History), parse("tarix"))
        assertEquals(VoiceCommand.Go(Dest.Home), parse("bosh sahifa"))
        assertEquals(false, PlaceNames.isHome(UzCommands.english("bosh sahifa")))
        assertEquals("a watch to find", "soat", UzCommands.english("soat"))
        assertEquals(VoiceCommand.ReadText, parse("matnni o'qi"))
    }

    /** As Vosk wrote them (the synthetic voice test, 2026-12-19). */
    @Test fun endingsMisheard() {
        assertEquals(VoiceCommand.Go(Dest.Scan(ScanMode.FULL)), parse("atrofiga qara"))
        assertEquals(VoiceCommand.Go(Dest.Saved(null)), parse("saqlaganlar"))
        assertEquals(VoiceCommand.ReadText, parse("matnni o'qib"))
        assertEquals(BusAsk.Route("72", BusAsk.About.WHERE), bus("yetmish ikkinchi avtobus qaerga boradi"))
    }

    /** An ending written as a word of its own (the spoken test on the emulator, 2026-12-19). */
    @Test fun endingsSetApart() {
        assertEquals(VoiceCommand.Go(Dest.Saved(null)), parse("saqlangan lar"))
        assertEquals(WalkCommand.GoTo("eng yaqin metro bekati"), walk("eng yaqin metro bekati ga olib bor"))
        assertEquals(VoiceCommand.Go(Dest.AddPerson(null)), parse("odam qo'sh ish"))
        assertEquals(VoiceCommand.Go(Dest.Search("kalitim")), parse("kalit im qayerda"))
    }

    @Test fun everyApostropheIsTheSame() {
        for (a in listOf("'", "‘", "’", "ʻ", "ʼ", "`", "")) {
            assertEquals(a, VoiceCommand.Stop, parse("to${a}xta"))
            assertEquals(a, GoAnswer.Next, GoAnswer.of(UzCommands.english("yo${a}q")))
        }
    }

    @Test fun questionsAndActions() {
        assertEquals(VoiceCommand.WhoIsThis, parse("bu kim"))
        assertEquals(VoiceCommand.WhatIsThis, parse("bu nima"))
        assertEquals(VoiceCommand.Help(null), parse("yordam ber"))
        assertEquals(VoiceCommand.Repeat, parse("takrorla"))
        assertEquals(VoiceCommand.Back, parse("orqaga"))
        assertEquals(VoiceCommand.Delete, parse("o‘chir"))
        assertEquals(VoiceCommand.StopListening, parse("mikrofonni o‘chir"))
        assertEquals(VoiceCommand.Start, parse("boshla"))
        assertEquals(VoiceCommand.Learner(on = true), parse("o‘rganish rejimini yoq"))
        assertEquals(VoiceCommand.Learner(on = false), parse("o‘rganish rejimini o‘chir"))
        assertEquals(VoiceCommand.SetLanguage(Lang.UZ), parse("o‘zbekcha"))
        assertEquals(VoiceCommand.SetLanguage(Lang.EN), parse("inglizcha"))
        assertEquals(QuickAsk.TIME, QuickAsk.of(UzCommands.english("soat necha")))
        assertEquals(QuickAsk.DATE, QuickAsk.of(UzCommands.english("bugun qaysi kun")))
        assertEquals(QuickAsk.WEATHER, QuickAsk.of(UzCommands.english("ob-havo qanday")))
    }

    /** Every phrase of the list has to mean something to a parser, or it is dead. */
    @Test fun everyWholePhraseIsUnderstood() {
        val dead = UzCommands.phrases().filter { (_, english) ->
            VoiceCommandParser.parse(english) is VoiceCommand.Unknown && GoAnswer.of(english) is GoAnswer.Other &&
                GoQuestion.of(english) == null && QuickAsk.of(english) == null && BusAsk.of(english) == null &&
                WalkCommands.parse(english) == null && DeviceAsk.of(english) == null && english !in setOf("replace", "skip", "another text")
        }
        assertEquals(emptyMap<String, String>(), dead)
    }

    @Test fun finding() {
        assertEquals(VoiceCommand.Go(Dest.Search("sumkam")), parse("sumkamni top"))
        assertEquals(VoiceCommand.Go(Dest.Search("qora sumkam")), parse("qora sumkamni topib ber"))
        assertEquals(VoiceCommand.Go(Dest.Search("kalitim")), parse("kalitim qayerda"))
        assertEquals(VoiceCommand.Go(Dest.Search("kalitim")), parse("kalitimni qayerga qo‘ydim"))
        assertEquals(VoiceCommand.Go(Dest.Search(null)), parse("biror narsani top"))
        val things = listOf(
            "sumkam" to "backpack", "telefonim" to "cell phone", "piyola" to "cup", "stul" to "chair", "stol" to "dining table",
            "it" to "dog", "to‘p" to "sports ball", "stullarni" to "chair",
        )
        for ((said, label) in things) assertEquals(said, label, SearchResolver.resolve(said, emptyList(), Lang.UZ)?.label)
        assertNull("\"find it\" in English is no dog", SearchResolver.resolve("it", emptyList(), Lang.EN))
    }

    @Test fun addingAndDeleting() {
        assertEquals(VoiceCommand.Go(Dest.AddPerson(null)), parse("odam qo‘sh"))
        assertEquals(VoiceCommand.Go(Dest.AddPerson("Kamola")), parse("Kamola ismli odam qo‘sh"))
        assertEquals(VoiceCommand.Go(Dest.AddItem(ItemKind.OBJECT, null)), parse("yangi narsa qo‘sh"))
        assertEquals("delete kalit", UzCommands.english("kalitni o‘chir"))
    }

    @Test fun places() {
        assertEquals(WalkCommand.GoTo("eng yaqin avtobus bekati"), walk("eng yaqin bekat"))
        assertEquals(WalkCommand.GoTo("eng yaqin dorixona"), walk("eng yaqin dorixonaga olib bor"))
        assertEquals(WalkCommand.GoTo("eng yaqin metro bekati"), walk("eng yaqin metro bekati qayerda"))
        assertEquals(WalkCommand.GoTo("eng yaqin shifoxona"), walk("eng yaqin shifoxonani top"))
        assertEquals(WalkCommand.GoTo("uy"), walk("meni uyga olib bor"))
        assertEquals(WalkCommand.GoTo("Chorsu"), walk("Chorsuga olib bor"))
        assertEquals(WalkCommand.GoTo("Chorsu metrosi"), walk("Chorsu metrosiga qanday boraman"))
        assertEquals(WalkCommand.GoTo("Do‘stlik"), walk("Do‘stlikka bor"))
        assertEquals(WalkCommand.SavePlace("uy"), walk("buni uy deb saqla"))
        assertEquals(WalkCommand.SavePlace("ishxona"), walk("shu joyni ishxona deb saqla"))
        assertEquals(WalkCommand.SavePlace(null), walk("shu joyni saqla"))
        assertEquals(GoQuestion.HOW_FAR, GoQuestion.of(UzCommands.english("qancha qoldi")))
        assertEquals(GoQuestion.WHERE_AM_I, GoQuestion.of(UzCommands.english("men qayerdaman")))
        assertEquals(GoQuestion.WHICH_WAY, GoQuestion.of(UzCommands.english("qaysi tomonga yuray")))
    }

    @Test fun buses() {
        assertEquals(BusAsk.Route("12", BusAsk.About.ALL), bus("o‘n ikkinchi avtobus"))
        assertEquals(BusAsk.Route("12", BusAsk.About.LAST), bus("o‘n ikkinchi avtobus qachongacha yuradi"))
        assertEquals(BusAsk.Route("12", BusAsk.About.OFTEN), bus("12-avtobus necha daqiqada keladi"))
        assertEquals(BusAsk.Route("1", BusAsk.About.ALL), bus("birinchi avtobus"))
        assertEquals(BusAsk.Route("121", BusAsk.About.FIRST), bus("yuz yigirma birinchi avtobus qachondan yuradi"))
        assertEquals(BusAsk.Route("13T", BusAsk.About.ALL), bus("13 T avtobus"))
        assertEquals(BusAsk.Look, bus("bu qaysi avtobus"))
        assertNull(bus("avtobus kartamni top"))
    }

    /** The same command politely, coaxingly, or with a word before it. */
    @Test fun waysToSayIt() {
        for (said in listOf("atrofga qara", "atrofga qarang", "atrofga qarachi", "qani, atrofga qara", "endi atrofga qarang", "iltimos, atrofga qaragin")) {
            assertEquals(said, VoiceCommand.Go(Dest.Scan(ScanMode.FULL)), parse(said))
        }
        assertEquals(VoiceCommand.ReadText, parse("bu yerda nima yozilgan"))
        assertEquals(VoiceCommand.Go(Dest.Settings), parse("sozlamalarni oching"))
        assertEquals(VoiceCommand.StopListening, parse("mikrofonni o‘chiring"))
        assertEquals(QuickAsk.TIME, QuickAsk.of(UzCommands.english("hozir soat nechchi bo‘ldi")))
        assertEquals(GoQuestion.WHICH_WAY, GoQuestion.of(UzCommands.english("qaerga boray")))
        assertEquals(WalkCommand.GoTo("eng yaqin dorixona"), walk("dorixona qayerda"))
        assertEquals("yoqing is no yo‘q", "yoqing", UzCommands.english("yoqing"))
        assertEquals("the first one", UzCommands.english("bir"))
        assertEquals("bus 21", UzCommands.english("yigirma birinchi avtobus"))
    }

    @Test fun answers() {
        assertEquals(GoAnswer.Yes, GoAnswer.of(UzCommands.english("ha")))
        assertEquals(GoAnswer.Next, GoAnswer.of(UzCommands.english("keyingisi")))
        assertEquals(GoAnswer.Pick(1), GoAnswer.of(UzCommands.english("ikkinchisi")))
        assertEquals(true, HelpAnswer.of(UzCommands.english("ha")))
        assertEquals(false, HelpAnswer.of(UzCommands.english("kerak emas")))
        assertTrue(SpeechStop.isBare(UzCommands.english("to‘xta")))
        assertTrue(SpeechStop.insistent(UzCommands.english("to‘xta to‘xta to‘xta")))
    }

    @Test fun wakeWord() {
        val isCommand = { t: String -> VoiceCommandParser.parse(t) !is VoiceCommand.Unknown }
        fun decide(text: String, awake: Boolean) = WakeWord.decide(UzCommands.english(text), awake, isCommand)
        for (eye in listOf("Eye", "ay", "ayt", "ai")) {
            assertEquals(eye, WakeResult.Wake, decide(eye, false))
            assertEquals(eye, WakeResult.Sleep, decide("$eye to‘xta", true))
            assertEquals(eye, WakeResult.Command("settings", wake = true), decide("$eye, sozlamalar", false))
        }
        assertEquals(WakeResult.Sleep, decide("ay to'xtab", true))
        assertEquals(WakeResult.Command("settings", wake = true), decide("a sozlamalar", false))
        assertEquals(WakeResult.Ignore, decide("sozlamalar", false))
    }

    @Test fun soundsAndNamesLikeEyeDoNotWake() {
        val isCommand = { t: String -> VoiceCommandParser.parse(t) !is VoiceCommand.Unknown }
        for (text in listOf("a", "ayn", "a kecha bordik", "Aygul", "ayiq", "ayol", "nigoh", "Nigoh, sozlamalar")) {
            assertEquals(text, WakeResult.Ignore, WakeWord.decide(UzCommands.english(text), false, isCommand))
        }
        assertEquals("Aygul", UzCommands.withoutWakeWord("Aygul"))
        assertEquals("Ali", UzCommands.withoutWakeWord("ay Ali"))
    }

    @Test fun theVoiceSaysEyeAsItSounds() {
        assertEquals("Meni uyg‘otish uchun ay deng.", Uz.spoken("Meni uyg‘otish uchun Eye deng."))
        assertEquals("Meyer", Uz.spoken("Meyer"))
    }

    @Test fun abbreviationsAreSpelledOutForTheVoice() {
        assertEquals("Dori-Darmon raqam 20 dorixonasi", Uz.spoken("Dori-Darmon №20 dorixonasi"))
        assertEquals("ji pi es signali kuchsiz", Uz.spoken("GPS signali kuchsiz"))
        assertEquals("matn yoki kyu ar kodga", Uz.spoken("matn yoki QR kodga"))
        assertEquals("te te ze bozori", Uz.spoken("TTZ bozori"))
        assertEquals("en be u", Uz.spoken("NBU"))
        assertEquals("4 daraja", Uz.spoken("4°"))
        assertEquals("Mirzo Ulug‘bek ko‘chasi", Uz.spoken("M. Ulug‘bek ko‘chasi"))
        assertEquals("em Yusuf ko‘chasi, she Rashidov", Uz.spoken("M. Yusuf ko‘chasi, Sh.Rashidov"))
        for (text in listOf("TATU", "MUM", "XX asr", "13T avtobus", "Chorsu, 2 metr, chapda.")) assertEquals(text, Uz.spoken(text))
    }

    @Test fun namesAndTalkAreLeftAlone() {
        for (text in listOf("Kamola", "Chorsu", "Amir Temur xiyoboni", "kecha bozorga bordik va juda charchadik", "My green bag", "Yordamjon")) {
            assertEquals(text, UzCommands.english(text))
        }
    }
}
