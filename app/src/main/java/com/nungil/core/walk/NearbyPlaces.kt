package com.nungil.core.walk

import com.nungil.contract.Lang

/** The kinds of place in the app's own file, with the words that ask for them (English, Uzbek, Russian; Korean). */
enum class PlaceKind(val code: String, private val en: String, private val ko: String, private val uz: String, private val uzAfterName: String, asked: List<String>, val askedKo: List<String>) {
    BUS(
        "bus", "bus stop", "버스 정류장", "avtobus bekati", "bekati",
        listOf("bus stop", "bus stops", "bus", "avtobus bekati", "avtobus bekat", "bekat", "bekati", "остановка", "автобусная остановка"),
        listOf("버스정류장", "버스정류소", "정류장", "정류소"),
    ),
    METRO(
        "metro", "metro station", "지하철역", "metro bekati", "metro bekati",
        listOf("metro station", "metro", "metro stop", "subway station", "subway stop", "subway", "metro stansiyasi", "metro bekati", "metro bekat", "metrosi", "metro stansiya", "станция метро"),
        listOf("지하철역", "전철역", "지하철", "전철"),
    ),
    PHARMACY(
        "pharmacy", "pharmacy", "약국", "dorixona", "dorixonasi",
        listOf("pharmacy", "pharmacies", "drugstore", "drug store", "chemist", "dorixona", "dorixonasi", "apteka"),
        listOf("약국"),
    ),
    CLINIC(
        "clinic", "clinic", "의원", "klinika", "klinikasi",
        listOf("clinic", "clinics", "polyclinic", "klinika", "klinikasi", "poliklinika", "poliklinikasi"),
        listOf("의원", "클리닉"),
    ),
    HOSPITAL(
        "hospital", "hospital", "병원", "shifoxona", "shifoxonasi",
        listOf("hospital", "hospitals", "shifoxona", "shifoxonasi", "kasalxona", "kasalxonasi", "больница"),
        listOf("병원"),
    );

    /** The phrases as folded words, the longest first: "metro station" before "metro". */
    internal val asked: List<List<String>> = asked.map { PlaceText.words(it) }.sortedByDescending { it.size }

    fun label(lang: Lang): String = lang.pick(en, ko, uz)

    /** What a walker says to go to the nearest one. */
    fun nearest(lang: Lang): String = lang.pick("nearest $en", "가까운 $ko", "eng yaqin $uz")

    /** After a name: "Chorsu metro bekati", "999 dorixonasi". */
    fun labelAfterName(lang: Lang): String = if (lang == Lang.UZ) uzAfterName else label(lang)
}

/** One spelling for the same word in Latin, Cyrillic and with any apostrophe: "Do‘stlik", "dostlik" and "Дўстлик". */
internal object PlaceText {
    private val CYRILLIC = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'е' to "e", 'ё' to "yo", 'ж' to "j", 'з' to "z",
        'и' to "i", 'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n", 'о' to "o", 'п' to "p", 'р' to "r",
        'с' to "s", 'т' to "t", 'у' to "u", 'ф' to "f", 'х' to "h", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "sh",
        'ъ' to "", 'ы' to "i", 'ь' to "", 'э' to "e", 'ю' to "yu", 'я' to "ya", 'ў' to "o", 'қ' to "k", 'ғ' to "g", 'ҳ' to "h",
    )
    private const val APOSTROPHES = "'`´ʻʼʹ‘’′"
    private val NOT_A_WORD = Regex("[^\\p{L}\\p{N}]+")

    fun words(text: String): List<String> {
        val latin = buildString {
            for (c in text.lowercase()) if (c !in APOSTROPHES) append(CYRILLIC[c] ?: c.toString())
        }
        return latin.split(NOT_A_WORD).filter { it.isNotEmpty() }
            .map { it.replace("kh", "h").replace('x', 'h').replace('q', 'k').replace("zh", "j") }
    }
}

/** A search on "Where to?": a [kind] of place, the [nearest] one or one with these [words] in its name. */
data class PlaceQuery(val kind: PlaceKind?, val nearest: Boolean, val words: List<String>) {

    /** "The nearest pharmacy" and nothing more: a command on any screen. */
    val isCommand: Boolean get() = kind != null && nearest && words.isEmpty()

    companion object {
        private val NEAREST = setOf("nearest", "closest", "nearby", "near", "yakin", "yakindagi")
        private val UZBEK = setOf("yakin", "yakindagi")
        private val FILLERS = setOf(
            "the", "a", "an", "any", "find", "show", "where", "wheres", "what", "whats", "is", "me", "my", "to", "go", "get",
            "take", "guide", "walk", "bring", "navigate", "directions", "please", "i", "need", "want", "how", "do", "eng",
            "kayerda", "kani", "top", "toping", "bormi", "bor", "kerak", "menga", "meni", "olib", "atrofda", "kaysi", "shu",
        )
        private val NEAREST_KO = listOf("가까운", "근처", "주변")
        private val FILLERS_KO = Regex("^(?:가장|제일|에있는|에|의|있는)+$")
        private val HANGUL = Regex("[가-힣]")

        fun of(text: String): PlaceQuery {
            if (HANGUL.containsMatchIn(text)) return ofKorean(text)
            val words = PlaceText.words(text)
            // The longest phrase first: "metro bekati" is a metro station, though "bekati" alone is a bus stop.
            for ((kind, phrase) in PHRASES) {
                val at = (0..words.size - phrase.size).firstOrNull { words.subList(it, it + phrase.size) == phrase } ?: continue
                val rest = words.subList(0, at) + words.subList(at + phrase.size, words.size)
                return PlaceQuery(kind, rest.any { it in NEAREST }, rest.filter { it !in NEAREST && it !in FILLERS })
            }
            return PlaceQuery(null, words.any { it in NEAREST }, words)
        }

        private val PHRASES by lazy { PlaceKind.entries.flatMap { kind -> kind.asked.map { kind to it } }.sortedByDescending { it.second.size } }

        /** Without spaces: the recognizer spaces Korean its own way. */
        private fun ofKorean(text: String): PlaceQuery {
            var rest = PlaceText.words(text).joinToString("")
            for (kind in PlaceKind.entries) {
                val word = kind.askedKo.firstOrNull { it in rest } ?: continue
                rest = rest.replaceFirst(word, "")
                val nearest = NEAREST_KO.any { it in rest }
                NEAREST_KO.forEach { rest = rest.replace(it, "") }
                return PlaceQuery(kind, nearest, if (rest.isEmpty() || FILLERS_KO.matches(rest)) emptyList() else listOf(rest))
            }
            return PlaceQuery(null, false, listOf(rest))
        }

        /** "nearest pharmacy" for every way of asking for it, or null when [text] is no such command. */
        fun command(text: String): String? {
            val q = of(text).takeIf { it.isCommand } ?: return null
            val kind = q.kind ?: return null
            return when {
                HANGUL.containsMatchIn(text) -> "가까운 ${kind.label(Lang.KO)}"
                PlaceText.words(text).any { it in UZBEK } -> "eng yaqin ${kind.label(Lang.UZ)}"
                else -> "nearest ${kind.label(Lang.EN)}"
            }
        }
    }
}

/**
 * Bus stops, metro, pharmacies, clinics and hospitals of Tashkent from the app's own file (assets/places.tsv, made by
 * tools/places/make_places.py from OpenStreetMap). Works offline. Nothing is found farther than [REACH_M].
 */
class NearbyPlaces private constructor(val date: String, private val entries: List<Entry>) {

    private class Entry(val kind: PlaceKind, val point: LatLon, val name: String, others: List<String>, val onRoad: Boolean) {
        /** Every name as folded words, the spoken one first. */
        val names: List<List<String>> by lazy { (listOf(name) + others).map { PlaceText.words(it) }.filter { it.isNotEmpty() } }
        val joined: List<String> by lazy { names.map { it.joinToString("") } }

        /** "Chorsu metro station"; the name alone when it says the kind itself; the kind when there is no name. */
        fun label(lang: Lang): String = when {
            name.isEmpty() -> kind.label(lang)
            kind.asked.any { phrase -> phrase.size == 1 && names.firstOrNull().orEmpty().any { it.startsWith(phrase[0]) } } -> name
            else -> "$name ${kind.labelAfterName(lang)}"
        }
    }

    private class Hit(val entry: Entry, val tier: Int, val metres: Double)

    /**
     * Places for the first of the [heard] guesses that has any: "nearest pharmacy" by distance, a name by how well it
     * fits and then by distance.
     */
    fun find(heard: List<String>, here: LatLon, lang: Lang): List<Place> {
        val near = within(here)
        if (near.isEmpty()) return emptyList()
        for (text in heard) {
            val q = PlaceQuery.of(text)
            val hits = when {
                q.kind == null -> named(near, q.words)
                q.words.isEmpty() -> near.filter { it.entry.kind == q.kind }
                // "Poliklinika 7" is also the name of a bus stop.
                else -> named(near.filter { it.entry.kind == q.kind }, q.words).ifEmpty { named(near, PlaceText.words(text)) }
            }
            if (hits.isNotEmpty()) return offer(hits, lang)
        }
        return emptyList()
    }

    /** Names that only sound like a guess. A last try: the recognizer writes Uzbek names as English words. */
    fun soundsLike(heard: List<String>, here: LatLon, lang: Lang): List<Place> {
        val keys = heard.map { soundKey(PlaceText.words(it).joinToString("")) }.filter { it.length >= MIN_SOUNDS }
        if (keys.isEmpty()) return emptyList()
        return offer(within(here).filter { hit -> hit.entry.joined.any { soundKey(it) in keys } }, lang)
    }

    /** Names of the nearest stops and stations, for the recognizer to lean towards. */
    fun names(here: LatLon, limit: Int): List<String> =
        within(here).filter { it.entry.name.isNotEmpty() && (it.entry.kind == PlaceKind.BUS || it.entry.kind == PlaceKind.METRO) }
            .sortedBy { it.metres }.map { it.entry.name }.distinct().take(limit)

    private fun soundKey(joined: String) = PlaceNames.key(joined)

    private fun within(here: LatLon): List<Hit> =
        entries.map { Hit(it, 0, Beacon.distanceMetres(here, it.point)) }.filter { it.metres <= REACH_M }

    private fun named(hits: List<Hit>, words: List<String>): List<Hit> {
        val joined = words.joinToString("")
        if (joined.length < MIN_LETTERS) return emptyList()
        return hits.mapNotNull { hit -> tier(hit.entry, words, joined)?.let { Hit(hit.entry, it, hit.metres) } }
    }

    /** 0: the name, 1: the beginning of it, 2: every word begins a word of it; null: another place. */
    private fun tier(entry: Entry, words: List<String>, joined: String): Int? = when {
        joined in entry.joined -> 0
        entry.joined.any { it.startsWith(joined) } -> 1
        entry.names.any { name ->
            words.all { w -> name.any { it == w || (w.length >= MIN_LETTERS && it.startsWith(w)) } }
        } -> 2
        else -> null
    }

    /** The best first, the same name once: both sides of a street and all entrances of a station are one place. */
    private fun offer(hits: List<Hit>, lang: Lang): List<Place> {
        val kept = mutableListOf<Entry>()
        for (hit in hits.sortedWith(compareBy<Hit>({ it.tier }, { it.metres }))) {
            val e = hit.entry
            val merge = if (e.kind == PlaceKind.METRO) MERGE_METRO_M else MERGE_M
            val said = e.name.isNotEmpty() && kept.any {
                it.kind == e.kind && it.joined.firstOrNull() == e.joined.firstOrNull() && Beacon.distanceMetres(it.point, e.point) <= merge
            }
            if (!said) kept += e
            if (kept.size == MAX) break
        }
        return kept.map { Place(it.label(lang), it.point, it.onRoad) }
    }

    companion object {
        const val REACH_M = 20_000.0
        private const val MERGE_M = 300.0
        private const val MERGE_METRO_M = 1_000.0
        private const val MAX = 4
        private const val MIN_LETTERS = 3
        private const val MIN_SOUNDS = 4

        val EMPTY = NearbyPlaces("", emptyList())

        /** The date in the file's first line, "# 2026-12-19 © …"; empty when there is none. */
        fun dateOf(firstLine: String): String = Regex("""^# (\d{4}-\d\d-\d\d)""").find(firstLine)?.groupValues?.get(1).orEmpty()

        /** Lines that cannot be read are left out. */
        fun parse(text: String): NearbyPlaces {
            val kinds = PlaceKind.entries.associateBy { it.code }
            val entries = text.lineSequence().mapNotNull { line ->
                val f = line.split('\t')
                val kind = kinds[f[0]] ?: return@mapNotNull null
                val lat = f.getOrNull(1)?.toDoubleOrNull() ?: return@mapNotNull null
                val lon = f.getOrNull(2)?.toDoubleOrNull() ?: return@mapNotNull null
                Entry(kind, LatLon(lat, lon), f.getOrNull(3).orEmpty(), f.getOrNull(4).orEmpty().split('|').filter { it.isNotEmpty() }, f.getOrNull(5) == "road")
            }.toList()
            return NearbyPlaces(dateOf(text.lineSequence().first()), entries)
        }
    }
}
