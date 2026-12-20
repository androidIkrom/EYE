package com.nungil.core.voice

/**
 * The command dictionary: a second recognizer listens for these phrases only, beside the one that writes down
 * anything. Measured on 662 command phrases (2026-12-19, a synthetic voice): right went from 547 to 624, and from 238 to
 * 474 with the voice changed and noisy. Of 238 pieces of real people's talk 7 were taken for a command, 4 before, so it is
 * believed only when the free recognizer heard something like it ([trusted]).
 */
object UzGrammar {
    /** What the dictionary recognizer answers for anything else. */
    private const val OTHER = "[unk]"

    /**
     * Words the recognizer's dictionary does not have, as two it has: it can only write what is in there, so
     * "saqlanganlar" was never once heard right. Found with the model (vosk-model-small-uz-0.22).
     */
    private val SPLIT: Map<String, String> = mapOf(
        "almashtir" to "almash tir", "chislo" to "chisloda", "nastroyka" to "nastroyki", "ostanovka" to "ostonov uka",
        "aptekaga" to "apteka ga", "aptekani" to "apteka ni", "bosganimni" to "bosgan imni",
        "blutuz" to "blu tuz", "blutuzni" to "blu tuz ni",
        "burilaman" to "burila man", "burilay" to "buri lay", "burilishlarni" to "burilishlar ni", "buyumlarim" to "buyumlar im", "divanim" to "divan im",
        "divanimni" to "divan imni", "dorim" to "dor im", "dorimni" to "dor imni", "dorixonani" to "dorixona ni",
        "ekrandaman" to "ekranda man", "ellikinchi" to "elli kinchi", "eshigimni" to "eshi gimni", "eshitma" to "eshit ma",
        "eshittir" to "eshit tir", "ettir" to "et tir", "hassam" to "has sam", "itimni" to "itim ni", "joylashuvim" to "joylashuv im",
        "joylashuvimni" to "joylashuv imni", "kalitim" to "kalit im", "kalitimni" to "kalit imni", "kamaytir" to "kamay tir",
        "kamerasini" to "kamerasi ni", "ko'zoynakdan" to "ko'zoynak dan", "ko'zoynakka" to "ko'zoynak ka",
        "mikrofoni" to "mikrofon i", "mikrofonini" to "mikrofon ini", "quloqchindan" to "quloqchin dan",
        "quloqchinga" to "quloqchin ga", "ulandimi" to "ulandi mi", "ulanganmi" to "ulangan mi",
        "karavotim" to "karavot im", "karavotimni" to "karavot imni", "kartam" to "kart am", "keyingisini" to "keyingisi ni",
        "ko'chadaman" to "ko'chada man", "ko'rganingni" to "ko'rganing ni", "kontrastni" to "kontrast ni", "kurtkam" to "kurt kam",
        "mashinalarim" to "mashinalar im", "mushugimni" to "mushugim ni", "muzlatkichim" to "muzlatkich im",
        "muzlatkichimni" to "muzlatkich imni", "muzlatkichni" to "muzlatkich ni", "noutbukim" to "noutbuk im",
        "noutbukimni" to "noutbuk imni", "pasportimni" to "pasportim ni", "piyolam" to "piy olam", "piyolamni" to "piy olamni",
        "poliklinikani" to "poliklinika ni", "poyabzalim" to "poyabzal im", "poyabzalni" to "poyabzal ni", "pultim" to "pul tim",
        "pultimni" to "pul timni", "qattaman" to "qatta man", "qayerdamiz" to "qayerda miz", "qoshig'imni" to "qoshig'im ni",
        "quloqchinim" to "quloqchin im", "quloqchinimni" to "quloqchin imni", "ro'yxatim" to "ro'yxat im",
        "saqlanganlar" to "saqlangan lar", "saqlanganlarni" to "saqlangan larni", "shisham" to "shish am", "shishamni" to "shi shamni",
        "skan" to "sk an", "skanerla" to "skaner la", "skanerlar" to "skaner lar", "skanerni" to "skaner ni", "soatim" to "soat im",
        "soyabonim" to "soyabon im", "soyabonimni" to "soyabon imni", "sozlamani" to "sozlama ni", "stakanimni" to "stakanim ni",
        "stolim" to "stol im", "stolimni" to "stol imni", "stulim" to "stul im", "tekshir" to "teks hir", "tinglama" to "tingla ma",
        "tushir" to "tush ir", "uzoqmi" to "uzoq mi", "yog'adimi" to "yog'adi mi", "yostig'imni" to "yostig'im ni",
    )

    /** In no form: these cannot be listened for, only hoped for. */
    private val UNKNOWN = setOf("eshigim", "hassamni", "kartamni", "ko'zoynagim", "kurtkamni", "nastroykalar", "naushnikni", "pogoda", "pult", "pultni", "ruchkam", "ruchkamni")

    /** Things people look for, as "sumkam", "sumkamni" and "sumka". */
    private val THINGS = mapOf(
        "sumka" to "sumkam", "telefon" to "telefonim", "kalit" to "kalitim", "ko'zoynak" to "ko'zoynagim", "hamyon" to "hamyonim",
        "stul" to "stulim", "stol" to "stolim", "kitob" to "kitobim", "soyabon" to "soyabonim", "piyola" to "piyolam", "stakan" to "stakanim",
        "shisha" to "shisham", "noutbuk" to "noutbukim", "pult" to "pultim", "soat" to "soatim", "quloqchin" to "quloqchinim",
        "kurtka" to "kurtkam", "poyabzal" to "poyabzalim", "hassa" to "hassam", "ruchka" to "ruchkam", "qoshiq" to "qoshig'im",
        "dori" to "dorim", "pasport" to "pasportim", "karta" to "kartam", "divan" to "divanim", "karavot" to "karavotim", "eshik" to "eshigim",
        "yostiq" to "yostig'im", "muzlatkich" to "muzlatkichim", "mashina" to "mashinam", "it" to "itim", "mushuk" to "mushugim",
    )
    private val NEAR = listOf("bekat", "avtobus bekati", "metro", "metro bekati", "dorixona", "apteka", "shifoxona", "kasalxona", "poliklinika")
    private val ORDINALS = listOf(
        "birinchi", "ikkinchi", "uchinchi", "to'rtinchi", "beshinchi", "oltinchi", "yettinchi", "sakkizinchi", "to'qqizinchi",
    )
    private val TENS = listOf("o'n", "yigirma", "o'ttiz", "qirq", "ellik", "oltmish", "yetmish", "sakson", "to'qson")
    private val TENTHS = listOf(
        "o'ninchi", "yigirmanchi", "o'ttizinchi", "qirqinchi", "ellikinchi", "oltmishinchi", "yetmishinchi", "saksoninchi", "to'qsoninchi",
    )
    private val ABOUT_A_BUS = listOf("qachongacha yuradi", "qayerga boradi", "necha daqiqada keladi", "qachondan yuradi", "qachon keladi", "jadvali")
    private val POLITE = mapOf(
        "qara" to "qarang", "top" to "toping", "o'qi" to "o'qing", "ayt" to "ayting", "och" to "oching", "saqla" to "saqlang",
        "boshla" to "boshlang", "o'chir" to "o'chiring", "yoq" to "yoqing", "ko'rsat" to "ko'rsating", "qidir" to "qidiring",
        "to'xtat" to "to'xtating", "qayt" to "qayting", "bor" to "boring",
    )
    const val WAKE = "ay"

    /** Every phrase to listen for, as people say them. */
    internal fun said(): Set<String> = buildSet {
        val whole = UzPhrases.STOP + UzPhrases.ALL.keys
        addAll(whole)
        for (phrase in whole) {
            val verb = phrase.substringAfterLast(' ')
            POLITE[verb]?.let { if (verb != phrase) add(phrase.removeSuffix(verb) + it) }
        }
        for ((thing, mine) in THINGS) {
            add("$mine qayerda")
            add("${mine}ni top")
            add("$thing top")
            add("${thing}ni top")
            add("$thing qayerda")
        }
        for (place in NEAR) {
            add("eng yaqin $place")
            add("eng yaqin $place qayerda")
            add("eng yaqin ${place}ga olib bor")
            add("eng yaqin ${place}ni top")
        }
        for (one in ORDINALS + TENTHS) ABOUT_A_BUS.forEach { add("$one avtobus $it") }
        for (ten in TENS) ORDINALS.forEach { add("$ten $it avtobus") }
        for (ten in TENS) add("yuz $ten birinchi avtobus")
        for (one in ORDINALS + TENTHS) add("yuz $one avtobus")
        for (place in listOf("uy", "ishxona", "maktab", "do'kon", "bekat")) {
            add("buni $place deb saqla")
            add("shu joyni $place deb saqla")
        }
        for (kind in listOf("odam", "narsa", "mashina")) {
            add("$kind qo'sh")
            add("$kind qo'shish")
            add("yangi $kind qo'sh")
        }
        add("meni uyga olib bor")
        add("uyga olib bor")
        // "Eye" in front of anything.
        add(WAKE)
        addAll(toList().filter { it != WAKE }.map { "$WAKE $it" })
    }

    /** [said] in words the model has. */
    internal fun phrases(): List<String> = said().mapNotNull { phrase ->
        val words = phrase.split(' ')
        if (words.any { it in UNKNOWN }) null else words.joinToString(" ") { SPLIT[it] ?: it }
    }.distinct()

    /** The dictionary as Vosk reads it: a JSON list. The phrases hold letters, spaces and "'" only. */
    fun json(): String = (phrases() + OTHER).joinToString(",", "[", "]") { "\"$it\"" }

    private val JOIN: List<Pair<Regex, String>> =
        SPLIT.entries.sortedByDescending { it.value.length }.map { (word, parts) -> Regex("(?<![\\p{L}'])$parts(?![\\p{L}'])") to word }

    /** Every phrase as [letters], to know one again however it was split. */
    private val KNOWN: Set<String> by lazy { said().map { letters(it) }.toSet() }

    /**
     * What the dictionary recognizer wrote, with the words it had to split put together again; null when it is none of
     * the phrases. In a talk it strings words of the dictionary together ("kim divan top"): that is no command. Only
     * the number of a bus may be one that is not listed.
     */
    private fun command(heard: String): String? {
        if (heard.isBlank() || OTHER in heard || "<unk>" in heard) return null
        val text = JOIN.fold(heard.trim()) { t, (parts, word) -> t.replace(parts, word) }
        return text.takeIf { letters(it) in KNOWN || UzCommands.command(it.removePrefix("$WAKE "))?.let(A_BUS::containsMatchIn) == true }
    }

    private val A_BUS = Regex("""\bbus \d""")

    /**
     * The guesses for one phrase: what was written freely and the command the dictionary found in it ([heard]). The
     * command comes last, because a screen that waits for a name takes the first guess; or first, when it is nearly
     * what was written: "ovozingni o'chir" would be "delete ovozing".
     *
     * "Eye" alone has to be the first guess or the dictionary's: among the lower ones it is any word that begins alike
     * ("aytish" in a talk woke the app, 2026-12-19).
     */
    fun guesses(free: List<String>, heard: String): List<String> {
        // "O'chirma" was said: neither the dictionary's "o'chir" nor a lower guess with it is the command.
        val dont = free.firstOrNull()?.let { UzCommands.negated(it) } == true
        val command = command(heard)?.takeIf { trusted(it, free) && (!dont || UzCommands.negated(it)) }
        val kept = free.filterIndexed { i, guess ->
            i == 0 || (command == WAKE || UzCommands.english(guess) != "eye") && (!dont || UzCommands.negated(guess))
        }
        return when {
            command == null -> kept
            nearly(command, free) -> (listOf(command) + kept).distinct()
            else -> (kept + command).distinct()
        }
    }

    /**
     * One word is easily found in any talk, so it has to be nearer to what the free recognizer wrote. And much more said
     * than the command is a talk with something like it inside.
     */
    private fun trusted(command: String, free: List<String>): Boolean = when {
        command == WAKE -> free.any { it.trim().lowercase() in LIKE_EYE }
        letters(free.first()).length > letters(command).length * MAX_LONGER -> false
        ' ' in command -> off(command, free) <= MAX_OFF_PHRASE
        else -> off(command, free) <= MAX_OFF_WORD
    }

    /** A phrase of its own, so near that the rest is a slip. With a thing in it ("yostig'imni top") the name may be another. */
    private fun nearly(command: String, free: List<String>): Boolean {
        if (' ' !in command) return false
        val off = off(command, free)
        return off == 0.0 || off <= MAX_OFF_SLIP && command.removePrefix("$WAKE ").let { it in UzPhrases.ALL || it in UzPhrases.STOP }
    }

    /** The part of the letters that differs between [command] and the nearest of the [free] guesses. */
    private fun off(command: String, free: List<String>): Double {
        val said = letters(command)
        return free.map { letters(it) }.filter { it.isNotEmpty() }
            .minOfOrNull { UzCommands.distance(said, it).toDouble() / maxOf(said.length, it.length) } ?: 1.0
    }

    private fun letters(text: String): String = text.lowercase().filter { it.isLetterOrDigit() }.replace('x', 'h')

    /** "Eye" as the free recognizer writes it when the dictionary hears it. */
    private val LIKE_EYE = setOf("eye", "ay", "ayt", "ai", "a", "ayn", "ayb")

    private const val MAX_OFF_WORD = 0.5
    private const val MAX_OFF_PHRASE = 0.7
    private const val MAX_LONGER = 1.5
    private const val MAX_OFF_SLIP = 0.34
}
