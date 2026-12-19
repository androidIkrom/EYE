package com.nungil.core.transport

/**
 * A question about a bus, on any screen: "when does bus 12 run", "last bus 12", "12번 버스", or "which bus is this"
 * for the camera. Every word has to belong to such a question: "bus stop 12" and "find my bus card" are none.
 */
sealed interface BusAsk {
    enum class About { ALL, FIRST, LAST, OFTEN, WHERE }

    data class Route(val number: String, val about: About) : BusAsk

    /** Read the number of the bus in front of the camera. */
    data object Look : BusAsk

    companion object {
        private val BUS = setOf("bus", "buses", "route", "avtobus")
        private val NUMBER_WORD = setOf("number", "no", "line")
        private val LAST = setOf("last", "until", "till", "end", "ends", "finish", "finishes", "late")
        private val FIRST = setOf("first", "start", "starts", "begin", "begins", "early")
        private val OFTEN = setOf("often", "next", "interval", "coming", "come", "comes", "arrive", "arrives", "arriving", "wait")
        private val WHERE = setOf("where", "go", "goes", "going")
        private val ALLOWED = LAST + FIRST + OFTEN + WHERE + setOf(
            "a", "the", "is", "does", "do", "will", "when", "what", "whats", "time", "times", "how", "long", "to", "at", "of", "for",
            "run", "runs", "running", "stop", "stops", "today", "now", "still", "tell", "me", "about", "please", "hey", "ok", "okay",
            "timetable", "schedule", "hours", "info", "information", "working", "work", "works", "it",
        )
        private val LOOK = setOf(
            "which", "what", "whats", "is", "this", "that", "it", "the", "a", "here", "number", "read", "tell", "me", "please", "check",
            "coming", "now", "arriving", "came", "has", "stopped", "look", "at", "hey", "ok", "okay", "see", "can", "you", "bus",
        )
        private val ROUTE = Regex("""[1-9]\d{0,2}t?""")

        fun of(text: String): BusAsk? {
            if (text.any { it in '가'..'힣' }) return ofKorean(text)
            val words = digits(
                text.lowercase().replace('т', 't').replace("'", "").replace("’", "").split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() },
            )
            val at = words.indices.filter { ROUTE.matches(words[it]) }
            if (at.isEmpty()) {
                val asks = words.any { it == "which" || it == "what" || it == "whats" || it == "read" || it == "number" || it == "check" }
                return if ("bus" in words && asks && words.all { it in LOOK }) Look else null
            }
            val i = at.singleOrNull() ?: return null
            // "Bus 12", "bus number 12", "12 bus".
            val named = when {
                words.getOrNull(i - 1) in BUS -> setOf(i - 1, i)
                words.getOrNull(i - 1) in NUMBER_WORD && words.getOrNull(i - 2) in BUS -> setOf(i - 2, i - 1, i)
                words.getOrNull(i + 1) in BUS -> setOf(i, i + 1)
                else -> return null
            }
            val rest = words.filterIndexed { k, _ -> k !in named }
            if (rest.any { it !in ALLOWED }) return null
            return Route(BusRoutes.key(words[i]), about(rest))
        }

        private fun about(rest: List<String>): About = when {
            "where" in rest -> About.WHERE
            rest.any { it in LAST } || "stop" in rest || "stops" in rest -> About.LAST
            rest.any { it in FIRST } -> About.FIRST
            rest.any { it in OFTEN } -> About.OFTEN
            rest.any { it in WHERE } -> About.WHERE
            else -> About.ALL
        }

        private val KO_NUMBER = Regex("""([1-9]\d{0,2}[tTтТ]?)번?버스|버스([1-9]\d{0,2}[tTтТ]?)번?""")
        private val KO_OTHER = listOf("정류장", "정류소", "찾아", "저장", "카드")
        private const val KO_MAX = 14

        /** Without spaces: the recognizer spaces Korean its own way. */
        private fun ofKorean(text: String): BusAsk? {
            val t = text.filter { it.isLetterOrDigit() }
            if ("버스" !in t || KO_OTHER.any { it in t }) return null
            val m = KO_NUMBER.find(t)
                ?: return Look.takeIf { t.none(Char::isDigit) && t.length <= KO_MAX && listOf("무슨", "몇번", "어떤", "어느", "번호").any { it in t } }
            val rest = t.removeRange(m.range)
            if (rest.length > KO_MAX || rest.any(Char::isDigit)) return null
            val about = when {
                listOf("막차", "까지", "끝").any { it in rest } -> About.LAST
                listOf("첫차", "부터", "시작").any { it in rest } -> About.FIRST
                listOf("자주", "마다", "간격", "언제와", "다음").any { it in rest } -> About.OFTEN
                "어디" in rest -> About.WHERE
                else -> About.ALL
            }
            return Route(BusRoutes.key(m.groupValues[1].ifEmpty { m.groupValues[2] }), about)
        }

        private val UNITS = listOf(
            "zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen",
            "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen",
        )
        private val TENS = listOf("twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

        /** "twenty six" as "26", "one hundred and one" as "101": the recognizer writes either. */
        private fun digits(words: List<String>): List<String> {
            val out = mutableListOf<String>()
            var i = 0
            while (i < words.size) {
                var value = 0
                var k = i
                if (words.getOrNull(k + 1) == "hundred" && words[k] in setOf("one", "a", "1")) {
                    value = 100
                    k += 2
                    if (words.getOrNull(k) == "and" && (words.getOrNull(k + 1) in UNITS || words.getOrNull(k + 1) in TENS)) k++
                }
                val ten = TENS.indexOf(words.getOrNull(k))
                if (ten >= 0) {
                    value += (ten + 2) * 10
                    k++
                }
                val unit = UNITS.indexOf(words.getOrNull(k))
                if (unit > 0 && (ten < 0 || unit < 10)) {
                    value += unit
                    k++
                }
                if (k == i) {
                    out += words[i]
                    i++
                } else {
                    out += value.toString()
                    i = k
                }
            }
            return out
        }
    }
}
