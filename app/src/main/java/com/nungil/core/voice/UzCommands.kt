package com.nungil.core.voice

import com.nungil.core.walk.PlaceQuery
import kotlin.math.abs

/**
 * Uzbek commands, said as the English ones the app already knows: "o‘n ikkinchi avtobus qachongacha yuradi" is
 * "last bus 12", "sumkamni top" is "find sumkam". Every parser behind it (VoiceCommandParser, WalkCommands, BusAsk,
 * GoQuestion, QuickAsk, the answers to a question) then works without knowing Uzbek. Names stay as they were said.
 *
 * Words are compared without apostrophes, and a long phrase may be a letter or two off, because the recognizer
 * writes one ending for another ("atrofiga qara", "matnni o‘qib"). Only for what was heard in Uzbek: "bor" and "top"
 * are English words too.
 */
object UzCommands {
    /** The English command for [text], or [text] itself when it is none (a name, a place, another language). */
    fun english(text: String): String {
        val wake = WAKE.find(text) ?: return command(text) ?: text
        val rest = text.substring(wake.range.last + 1).trim()
        return if (rest.isEmpty()) "nigoh" else "nigoh " + (command(rest) ?: rest)
    }

    /** [text] as it was said, without "Nigoh" in front. */
    fun withoutWakeWord(text: String): String = text.replace(WAKE, "").trim()

    /** "Chorsuga" and "Do‘stlikka" as the places' own names; none when [place] has no ending of direction. */
    fun withoutDirection(place: String): List<String> =
        listOf(place.trim().replace(TO, "").trim()).filter { it.length >= MIN_PLACE && it != place.trim() }

    private const val MIN_PLACE = 3

    private val WAKE = Regex("""^\s*(nigohim|nigoh)\b[\s,.!?]*""", RegexOption.IGNORE_CASE)

    /** A word as [said] (an apostrophe is part of a name: "Do‘stlik") and [bare], as it is compared. */
    private class Word(val said: String) {
        val bare: String = said.lowercase().filter { it.isLetterOrDigit() && it !in MODIFIERS }.replace('x', 'h')
    }

    /** Apostrophes that count as letters in Unicode (ʻ ʼ ʹ). */
    private const val MODIFIERS = "ʻʼʹ"

    private fun words(text: String): List<Word> = text.split(Regex("[\\s,.!?;:]+")).map { Word(it) }.filter { it.bare.isNotEmpty() }

    /** The command for [text], or null. */
    fun command(text: String): String? {
        val all = words(text.replace("-", " ").replace(LOOSE_ENDING, "$1"))
        // "Iltimos, menga ayt …": politeness around a command.
        val w = all.filterNot { it.bare in POLITE }.ifEmpty { all }
        if (w.isEmpty()) return null
        val b = w.map { it.bare }
        return whole(b) ?: bus(b) ?: nearest(b) ?: payload(w, b) ?: loose(b)
    }

    /** The recognizer sets an ending apart as a word of its own: "saqlangan lar", "bekati ga", "kalit im". None is a word. */
    private val LOOSE_ENDING = Regex("""(?<=\p{L}{2})\s+(lar|larni|larim|ga|ni|dan|ning|im|imni|m)(?=\s|$)""")

    private val POLITE = setOf("iltimos", "marhamat", "menga", "aytib", "bering", "ber", "aytchi")

    // Whole phrases --------------------------------------------------------------------------------------

    private val STOP = setOf("tohta", "tohtat", "tohtang", "bas", "yetar", "jim", "stop")

    /** Without apostrophes, "x" as "h". */
    private val WHOLE: Map<String, String> = buildMap {
        fun of(english: String, vararg uzbek: String) = uzbek.forEach { put(it, english) }
        // Answers.
        of("yes", "ha", "ha ha", "albatta", "mayli", "hop", "hop boladi", "boladi", "togri", "ketdik", "ha shu", "shu", "ha kerak", "kerak", "ha boshla")
        of("no", "yoq", "yoq yoq", "kerak emas", "kerakmas", "yoq kerak emas", "yoq rahmat", "notogri", "bu emas", "yoq bu emas", "shu emas")
        of("next", "keyingisi", "keyingi", "boshqasi", "boshqa", "boshqa joy", "keyingi joy")
        of("the first one", "birinchisi", "birinchi", "bir", "bir raqam")
        of("the second one", "ikkinchisi", "ikkinchi", "ikki", "ikki raqam")
        of("the third one", "uchinchisi", "uchinchi", "uch", "uch raqam")
        of("options", "variantlar", "royhat", "hammasini ayt", "qanday variantlar bor")
        of("replace", "almashtir", "almashtirish", "ornini almashtir", "qayta organ")
        of("skip", "otkazib yubor", "otkaz", "oqima")
        of("another text", "boshqa matn", "boshqa yozuv", "boshqa matnni oqi")
        // Going.
        of(
            "how far", "qancha qoldi", "yana qancha qoldi", "qancha yol qoldi", "necha metr qoldi", "necha daqiqa qoldi",
            "qachon yetib boraman", "qachon yetamiz", "uzoqmi", "masofa", "qancha vaqt qoldi",
        )
        of("what's next", "keyin nima", "keyingi burilish", "keyin qayerga", "keyingi qadam", "endi nima")
        of("which way", "qayerga yuray", "qaysi tomonga", "qaysi tomonga yuray", "qayoqqa yuray", "qayerga yurish kerak", "yonalish", "qayoqqa")
        of("where am i", "men qayerdaman", "qayerdaman", "bu qaysi kocha", "qaysi kochadaman", "joylashuvim", "hozir qayerdaman")
        of("quiet updates", "habarlarni ochir", "kamroq gapir", "habarlar kerak emas")
        of("updates on", "habarlarni yoq", "habarlarni yoqing")
        of("go mode", "navigatsiya", "yol korsat", "yol korsatish", "qayerga boramiz", "biror joyga bor", "bir joyga bor", "joy qidir")
        of("save this place", "shu joyni saqla", "bu joyni saqla", "joyni saqla", "buni saqla", "shu yerni saqla", "bu yerni saqla")
        of("go to uy", "uyga", "uyimga", "uyga qaytamiz", "uyga qaytaylik")
        // The time, the date, the weather.
        of(
            "what time is it", "soat necha", "soat nechi", "soat nechchi", "hozir soat necha", "soat necha boldi", "vaqt necha",
            "soatni ayt", "vaqt",
        )
        of(
            "what is the date", "bugun qaysi kun", "bugun nima kun", "qaysi kun", "bugun nechanchi", "bugun sana nechchi", "sana",
            "bugungi sana", "bugun qanaqa kun", "bugun nechanchi sana",
        )
        of(
            "weather", "ob havo", "ob havo qanday", "havo qanday", "bugun havo qanday", "ob havoni ayt", "ob havo malumoti", "harorat",
            "yomgir yogadimi",
        )
        // Screens.
        of(
            "look around", "atrofga qara", "atrofiga qara", "atrofimga qara", "atrofga", "atrofni skanerla", "atrofni korsat",
            "atrofda nima bor", "atrofimda nima bor", "toliq skaner", "skaner", "skanerla", "skan", "atrofni ayt",
        )
        of("live scan", "jonli skaner", "jonli", "jonli skan", "jonli korsat", "jonli rejim")
        of("walk mode", "yurish rejimi", "yurish", "yuramiz", "piyoda", "piyoda rejimi", "yurish rejimini och", "tosiqlar")
        of("scan menu", "skaner menyusi")
        of("saved", "saqlanganlar", "saqlanganlarni och", "saqlangan", "royhatim", "mening royhatim")
        of("saved people", "saqlangan odamlar", "odamlar", "odamlarni korsat")
        of("saved objects", "saqlangan narsalar", "narsalar", "narsalarim", "buyumlar")
        of("saved cars", "saqlangan mashinalar", "mashinalar")
        of("settings", "sozlamalar", "sozlamalarni och", "sozlama", "sozlash")
        of("history", "tarih", "tarihni och", "tarihni korsat", "ohirgi skanerlar")
        // Not "home": on "Where to?" that is the user's own home.
        of("home screen", "bosh sahifa", "bosh sahifaga", "bosh ekran", "bosh menyu", "asosiy ekran", "asosiy sahifa", "menyu")
        of("read text", "matnni oqi", "matn oqi", "yozuvni oqi", "matn", "oqish", "matn oqish", "kodni oqi")
        of("read", "oqi", "oqing", "ha oqi", "oqib", "eshittir")
        of("find", "top", "topish", "qidir", "qidirish", "qidiruv", "biror narsani top", "narsa top", "biror narsa top")
        // Questions.
        of("who is this", "bu kim", "kim bu", "oldimda kim bor", "oldimda kim", "u kim", "bu odam kim")
        of("what is this", "bu nima", "nima bu", "oldimda nima bor", "oldimda nima", "nima koryapsan", "qolimda nima bor", "qolimdagi nima")
        of(
            "help", "yordam", "nima deyish mumkin", "nima qila olasan", "nima deyin", "buyruqlar", "qanday ishlatiladi",
            "bu qaysi ekran",
        )
        of(
            "which bus is this", "bu qaysi avtobus", "qaysi avtobus", "qaysi avtobus keldi", "qaysi avtobus kelyapti", "avtobus raqami",
            "avtobus raqamini oqi", "avtobus raqamini ayt", "bu nechanchi avtobus", "nechanchi avtobus",
        )
        // Doing.
        of("start", "boshla", "boshlash", "davom et", "davom ettir", "boshlang", "davom")
        of("repeat", "takrorla", "qayta ayt", "yana ayt", "nima deding", "qaytar", "eshitmadim", "yana bir marta", "takrorlang")
        of("back", "orqaga", "orqaga qayt", "qayt", "ortga", "ortga qayt", "chiqish", "chiq", "yop")
        of("delete", "ochir", "ochirib tashla", "ochirish", "olib tashla", "ha ochir", "yana ochir")
        of("pause", "tohtatib tur", "pauza")
        of("switch camera", "kamerani almashtir", "kamerani ozgartir", "boshqa kamera", "kamera")
        of("front camera", "old kamera", "oldi kamera", "oldingi kamera", "selfi", "ol kamera", "ov kamera")
        of("back camera", "orqa kamera", "orqadagi kamera")
        of("stop navigation", "yolni tohtat", "navigatsiyani tohtat", "yol korsatishni tohtat", "borishni bekor qil", "bekor qil")
        of("stop listening", "mikrofonni ochir", "tinglama", "tinglashni tohtat", "ovozli buyruqlarni ochir", "ovozni ochir", "eshitma")
        // Settings.
        of("uzbek", "ozbekcha", "ozbek tili", "ozbek tilida gapir", "ozbekcha gapir", "til ozbekcha")
        of("english", "inglizcha", "ingliz tili", "ingliz tilida gapir", "inglizcha gapir", "til inglizcha")
        of("korean", "koreyscha", "koreys tili", "koreyscha gapir")
        of("learner mode on", "organish rejimi", "organish rejimini yoq")
        of("learner mode off", "organish rejimini ochir")
        of("clock directions on", "soat yonalishi", "soat yonalishini yoq", "yonalishni soatda ayt", "soat boyicha ayt")
        of("clock directions off", "soat yonalishini ochir", "yonalishni soz bilan ayt", "soz bilan ayt")
        of("high contrast on", "yuqori kontrast", "yuqori kontrastni yoq", "kontrastni yoq")
        of("high contrast off", "yuqori kontrastni ochir", "kontrastni ochir")
        of("colours on", "ranglarni ayt", "ranglarni yoq", "rangini ayt")
        of("colours off", "ranglarni aytma", "ranglarni ochir")
        of("speak results on", "natijalarni ayt", "natijalarni yoq")
        of("speak results off", "natijalarni aytma", "natijalarni ochir")
        of("model accurate", "aniq model", "modelni aniq qil")
        of("model fast", "tez model", "modelni tez qil")
        of("model light", "yengil model")
        of("more sure", "aniqroq ayt", "ishonchliroq", "ishonchni oshir", "kamroq ayt")
        of("less sure", "koproq ayt", "ishonchni kamaytir")
    }

    /** The whole phrases and what they mean, for the tests. */
    internal fun phrases(): Map<String, String> = WHOLE

    private fun whole(b: List<String>): String? {
        // "To‘xta to‘xta to‘xta" stays three stops: that many are meant (SpeechStop).
        if (b.all { it in STOP }) return b.joinToString(" ") { "stop" }
        return WHOLE[b.joinToString(" ")]
    }

    /**
     * One letter off in a phrase of [LOOSE_MIN] letters, two in one of [LOOSE_LONG]: the recognizer's other ending.
     * Two opposite commands can be this near ("ranglarni ayt" and "ranglarni aytma"), so only the single nearest counts.
     */
    private fun loose(b: List<String>): String? {
        val said = b.joinToString(" ")
        if (said.length < LOOSE_MIN) return null
        val allowed = if (said.length >= LOOSE_LONG) 2 else 1
        val near = WHOLE.entries
            .filter { (k, _) -> k.length >= LOOSE_MIN && abs(k.length - said.length) <= allowed && k.count { it == ' ' } == b.size - 1 }
            .map { (k, english) -> english to distance(k, said) }
            .filter { it.second <= allowed }
        val best = near.minOfOrNull { it.second } ?: return null
        return near.filter { it.second == best }.map { it.first }.distinct().singleOrNull()
    }

    // Buses ----------------------------------------------------------------------------------------------

    private val UNITS = listOf("bir", "ikki", "uch", "tort", "besh", "olti", "yetti", "sakkiz", "toqqiz")
    private val TENS = listOf("on", "yigirma", "ottiz", "qirq", "ellik", "oltmish", "yetmish", "sakson", "toqson")
    private val NOT_A_ROUTE = listOf("bekat", "top", "qidir", "saqla", "karta", "yaqin")
    private val BUS_FILLERS = setOf(
        "haqida", "jadval", "jadvali", "jadvalini", "bugun", "yuradi", "yuradimi", "qanday", "malumot", "ishlaydi", "ishlaydimi", "bormi",
    )

    /** "O‘n ikkinchi avtobus …", "12-avtobus …", "avtobus o‘n ikki". */
    private fun bus(b: List<String>): String? {
        val at = b.indexOfFirst { it.startsWith("avtobus") || it.startsWith("marshrut") }
        if (at < 0 || b.any { w -> NOT_A_ROUTE.any { w.startsWith(it) } }) return null
        val (number, used) = numberBefore(b, at) ?: numberAfter(b, at) ?: return null
        val rest = b.filterIndexed { i, word -> i != at && i !in used && word != "raqamli" }
        fun any(vararg starts: String) = rest.any { w -> starts.any { w.startsWith(it) } }
        return when {
            any("qayer", "qaer", "qayoq") -> "where does bus $number go"
            any("qachongacha", "nechagacha", "nechchigacha", "ohirgi", "gacha", "tugaydi", "tohtaydi") -> "last bus $number"
            any("qachondan", "nechadan", "nechchidan", "boshla", "birinchi", "ertalab") -> "first bus $number"
            any("tez", "necha", "nechchi", "qachon", "oraliq", "interval", "keladi", "kutish", "keyingi") -> "how often is bus $number"
            rest.all { it in BUS_FILLERS } -> "bus $number"
            else -> null
        }
    }

    private fun numberBefore(b: List<String>, at: Int): Pair<String, IntRange>? {
        val end = if (b.getOrNull(at - 1) == "raqamli") at - 1 else at
        for (start in maxOf(0, end - MAX_NUMBER_WORDS) until end) number(b.subList(start, end))?.let { return it to (start until end) }
        return null
    }

    private fun numberAfter(b: List<String>, at: Int): Pair<String, IntRange>? {
        for (end in minOf(b.size, at + 1 + MAX_NUMBER_WORDS) downTo at + 2) number(b.subList(at + 1, end))?.let { return it to (at + 1 until end) }
        return null
    }

    private val DIGITS = Regex("""([1-9]\d{0,2}t?)(?:inchi|nchi|chi)?""")

    /** "on ikkinchi" as 12, "yuz yigirma bir" as 121, "12" and "13 t" as they are; null when it is no number. */
    private fun number(b: List<String>): String? {
        if (b.isEmpty()) return null
        if (b.size > 1 && (b.last() == "t" || b.last() == "te")) return number(b.dropLast(1))?.let { it + "t" }
        if (b.size == 1) DIGITS.matchEntire(b[0])?.let { return it.groupValues[1] }
        var value = 0
        var last = Int.MAX_VALUE
        for ((i, word) in b.withIndex()) {
            val w = if (i == b.lastIndex) cardinal(word) else word
            val n = when (w) {
                "yuz" -> 100
                in TENS -> (TENS.indexOf(w) + 1) * 10
                in UNITS -> UNITS.indexOf(w) + 1
                else -> return null
            }
            // Hundred, tens and units in this order, each once; "bir yuz" is a hundred too.
            if (n == 100 && i == 1 && value == 1) value = 0 else if (place(n) >= last) return null
            value += n
            last = place(n)
        }
        return value.toString()
    }

    private fun place(n: Int) = if (n >= 100) 100 else if (n >= 10) 10 else 1

    private fun cardinal(word: String): String {
        for (ending in listOf("inchi", "nchi")) {
            if (word.endsWith(ending)) word.dropLast(ending.length).let { if (it in UNITS || it in TENS || it == "yuz") return it }
        }
        return word
    }

    private const val MAX_NUMBER_WORDS = 4

    // Places and things ----------------------------------------------------------------------------------

    private val PLACE_WORDS = listOf("bekat", "metro", "dorihona", "apteka", "shifohona", "kasalhona", "poliklinika", "klinika", "avtobus", "stansiya")
    private const val MAX_ENDING = 6

    /** "Eng yaqin bekat" and "eng yaqin bekatga olib bor": PlaceQuery knows the words, not their endings. */
    private fun nearest(b: List<String>): String? {
        if (b.none { it.startsWith("yaqin") }) return null
        val plain = b.map { word -> PLACE_WORDS.firstOrNull { word.startsWith(it) && word.length - it.length <= MAX_ENDING } ?: word }
            .filterNot { it.startsWith("qayer") || it.startsWith("qaer") || it.startsWith("korsat") || it in GO_VERBS || it in GOING || it in FIND }
        return PlaceQuery.command(plain.joinToString(" "))
    }

    private val GOING = setOf("olib", "yol", "qanday", "boladi", "meni", "kerak")
    private val FIND = setOf("top", "topib", "toping", "qidir", "qidirib", "qidiring", "izla", "izlab")
    private val WHERE = setOf("qayerda", "qaerda", "qani", "qayerga", "qaerga")
    private val GO_VERBS = setOf(
        "bor", "boring", "boraylik", "boramiz", "boraman", "borish", "yetakla", "yuraylik", "bormoqchiman", "yur", "borsam", "boray", "ketdik",
    )
    private val SAVE = setOf("saqla", "saqlang", "saqlab")
    private val THIS = setOf("bu", "buni", "shu", "shuni", "joyni", "yerni", "joy", "yer")
    private val ADD = setOf("qosh", "qoshish", "qoshing", "organ", "tanishtir", "yangi", "eslab")
    private val ADD_FILLERS = setOf("ismli", "ismi", "nomli", "nomi", "degan", "deb", "bilan", "ol", "qol", "bir", "ish")
    private val DELETE = setOf("ochir", "ochirib", "ochiring")

    private fun payload(w: List<Word>, b: List<String>): String? = save(w, b) ?: add(w, b) ?: delete(w, b) ?: go(w, b) ?: find(w, b)

    /** "Buni uy deb saqla", "shu joyni ishxona nomi bilan saqla". */
    private fun save(w: List<Word>, b: List<String>): String? {
        val verb = b.indexOfFirst { it in SAVE }
        val called = b.indexOfFirst { it == "deb" || it == "nomi" || it == "nomida" }
        if (verb < 0 || called <= 0 || called > verb) return null
        val name = w.subList(0, called).dropWhile { it.bare in THIS }.joinToString(" ") { it.said }
        return if (name.isEmpty()) null else "save this place as $name"
    }

    /** "Odam qo‘sh", "Kamola ismli odam qo‘sh", "yangi narsa qo‘sh". */
    private fun add(w: List<Word>, b: List<String>): String? {
        if (b.none { it in ADD }) return null
        val at = b.indexOfFirst { kind(it) != null }
        if (at < 0) return null
        val name = w.filterIndexed { i, word -> i != at && word.bare !in ADD && word.bare !in ADD_FILLERS }.joinToString(" ") { it.said }
        return "add ${kind(b[at])} $name".trim()
    }

    private fun kind(b: String): String? = when (b) {
        "odam", "odamni", "kishi", "kishini", "yuz", "yuzni", "tanish", "tanishim", "tanishimni" -> "person"
        "mashina", "mashinani", "mashinam", "mashinamni" -> "car"
        "narsa", "narsani", "narsamni", "buyum", "buyumni", "buyumimni" -> "object"
        else -> null
    }

    /** "Kalitni o‘chir". */
    private fun delete(w: List<Word>, b: List<String>): String? {
        val at = b.indexOfFirst { it in DELETE }
        return if (at <= 0) null else "delete " + thing(w.subList(0, at))
    }

    private val TO = Regex("(?:ga|ka|qa)$", RegexOption.IGNORE_CASE)
    private val HOME = setOf("uy", "uyim", "uyimiz")
    private val SCREENS = setOf("settings", "history", "home screen", "saved", "saved people", "saved objects", "saved cars", "live scan", "walk mode", "scan menu")

    /** "Chorsuga olib bor", "Chorsu metrosiga qanday boraman", "meni uyga olib bor". */
    private fun go(w: List<Word>, b: List<String>): String? {
        val shows = b.size > 2 && b[b.size - 2] == "yol" && b.last().startsWith("korsat")
        if (b.last() !in GO_VERBS && !shows) return null
        val to = b.indexOfLast { it.length > 3 && TO.containsMatchIn(it) }
        if (to < 0) return null
        val place = w.subList(0, to).dropWhile { it.bare == "meni" || it.bare == "bizni" } + Word(w[to].said.replace(TO, ""))
        val bare = place.joinToString(" ") { it.bare }
        WHOLE[bare]?.let { screen -> if (screen in SCREENS) return screen }
        return "go to " + if (bare in HOME) "uy" else place.joinToString(" ") { it.said }
    }

    /** "Sumkamni top", "kalitim qayerda", "kalitimni qayerga qo‘ydim". */
    private fun find(w: List<Word>, b: List<String>): String? {
        val at = b.indexOfFirst { it in FIND || it in WHERE }
        if (at < 0) return null
        // "Qayerga" asks for a thing only with "where did I put it".
        if ((b[at] == "qayerga" || b[at] == "qaerga") && b.none { it.startsWith("qoy") || it.startsWith("tashla") }) return null
        val name = thing(if (at > 0) w.subList(0, at) else w.drop(1).filterNot { it.bare in FIND || it.bare in WHERE })
        return if (name.isEmpty()) null else "find $name"
    }

    /** The thing of a command, without its object ending: "qora sumkamni" is "qora sumkam". */
    private fun thing(w: List<Word>): String {
        val said = w.dropWhile { it.bare == "mening" || it.bare == "meni" }.map { it.said }
        val last = said.lastOrNull() ?: return ""
        return (said.dropLast(1) + if (last.length > 4 && last.lowercase().endsWith("ni")) last.dropLast(2) else last).joinToString(" ")
    }

    private const val LOOSE_MIN = 7
    private const val LOOSE_LONG = 12

    private fun distance(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val next = IntArray(b.length + 1)
            next[0] = i
            for (j in 1..b.length) next[j] = minOf(row[j] + 1, next[j - 1] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            row = next
        }
        return row[b.length]
    }
}
