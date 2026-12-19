package com.nungil.core.transport

import com.nungil.contract.Lang
import com.nungil.core.weather.Clock

/** When a route runs on one day, in minutes after midnight. */
data class BusHours(val start: Int, val end: Int)

/** One route of the official list: its [number] ("12", "13T"), both ends, and the [uzbek] name as written on the bus. */
data class BusRoute(
    val number: String,
    val from: String,
    val to: String,
    val uzbek: String,
    val weekday: BusHours,
    val saturday: BusHours,
    val sunday: BusHours,
    /** Minutes between buses, "11-13" or "15". */
    val interval: String,
) {
    /** [dayOfWeek] 1 = Monday .. 7 = Sunday. */
    fun hours(dayOfWeek: Int): BusHours = when (dayOfWeek) {
        6 -> saturday
        7 -> sunday
        else -> weekday
    }
}

/**
 * Tashkent's bus routes from the state open data portal (data.egov.uz 1-003-0013), in the app's own file
 * assets/bus_routes.tsv made by tools/places/make_bus_routes.py. The plan only: where a bus is now is not in it.
 */
class BusRoutes private constructor(val date: String, private val byNumber: Map<String, BusRoute>) {
    val size: Int get() = byNumber.size

    fun find(number: String): BusRoute? = byNumber[key(number)]

    companion object {
        val EMPTY = BusRoutes("", emptyMap())

        /** "13т" and "13T" are one route; the portal writes the T in Cyrillic. */
        fun key(number: String): String = number.trim().uppercase().replace('Т', 'T')

        fun dateOf(firstLine: String): String = Regex("""^# (\d{4}-\d\d-\d\d)""").find(firstLine)?.groupValues?.get(1).orEmpty()

        /** Lines that cannot be read are left out. */
        fun parse(text: String): BusRoutes {
            val routes = text.lineSequence().mapNotNull { line ->
                val f = line.split('\t')
                if (f.size != 8 || f[0].isBlank() || f[7].isBlank()) return@mapNotNull null
                val (week, saturday, sunday) = f.subList(4, 7).map { hours(it) ?: return@mapNotNull null }
                BusRoute(key(f[0]), f[1], f[2], f[3], week, saturday, sunday, f[7])
            }
            return BusRoutes(dateOf(text.lineSequence().first()), routes.associateBy { it.number })
        }

        private fun hours(text: String): BusHours? {
            val m = Regex("""(\d\d):(\d\d)-(\d\d):(\d\d)""").matchEntire(text) ?: return null
            val (h1, m1, h2, m2) = m.destructured.toList().map { it.toInt() }
            return BusHours(h1 * 60 + m1, h2 * 60 + m2)
        }
    }
}

object BusPhrases {
    /** "13T" letter by letter. */
    private fun said(number: String) = number.replace("T", " T")

    /** "12-avtobus", "13 T raqamli avtobus": "13 T avtobus" sounds like "13 ta avtobus", thirteen buses. */
    private fun bus(number: String) = if (number.endsWith('T')) "${said(number)} raqamli avtobus" else "$number-avtobus"

    /** "Bus 12, Koylik Dehkan Bazaar to Kushbegi District." */
    fun name(route: BusRoute, lang: Lang): String =
        lang.pick(
            "Bus ${said(route.number)}, ${route.from} to ${route.to}.",
            "${said(route.number)}번 버스, ${route.from}에서 ${route.to}까지예요.",
            "${bus(route.number)}, ${route.uzbek}.",
        )

    /** The answer for today: [dayOfWeek] 1 = Monday .. 7 = Sunday, [minute] of the day in Tashkent. */
    fun answer(route: BusRoute, about: BusAsk.About, dayOfWeek: Int, minute: Int, lang: Lang): String {
        val ko = lang == Lang.KO
        val n = said(route.number)
        val hours = route.hours(dayOfWeek)
        val from = time(hours.start, lang)
        val until = time(hours.end, lang)
        val every = route.interval.replace("-", lang.pick(" to ", "~", "-"))
        val now = when {
            minute < hours.start -> lang.pick(" It has not started yet.", " 아직 운행 전이에요.", " U hali yurishni boshlamagan.")
            minute > hours.end -> lang.pick(" It has finished for today.", " 오늘 운행은 끝났어요.", " Bugungi qatnov tugagan.")
            else -> ""
        }
        return when (about) {
            BusAsk.About.ALL ->
                lang.pick(
                    "Tashkent ${name(route, lang).replaceFirstChar { it.lowercase() }} By the timetable it runs today from $from to $until, every $every minutes.$now",
                    "타슈켄트 ${name(route, lang)} 시간표로는 오늘 ${from}부터 ${until}까지, ${every}분마다 다녀요.$now",
                    "Toshkentdagi ${name(route, lang)} Jadvalga ko‘ra bugun soat ${from}dan ${until}gacha, har $every daqiqada yuradi.$now",
                )
            BusAsk.About.LAST ->
                lang.pick(
                    "By the timetable, Tashkent bus $n runs today until $until.$now",
                    "시간표로는 타슈켄트 ${n}번 버스가 오늘 ${until}까지 다녀요.$now",
                    "Jadvalga ko‘ra Toshkentdagi ${bus(route.number)} bugun soat ${until}gacha yuradi.$now",
                )
            BusAsk.About.FIRST ->
                lang.pick(
                    "By the timetable, Tashkent bus $n starts today at $from.",
                    "시간표로는 타슈켄트 ${n}번 버스가 오늘 ${from}부터 다녀요.",
                    "Jadvalga ko‘ra Toshkentdagi ${bus(route.number)} bugun soat ${from}da yura boshlaydi.",
                )
            BusAsk.About.OFTEN ->
                lang.pick(
                    "By the timetable, Tashkent bus $n comes every $every minutes. I can't tell where it is now.$now",
                    "시간표로는 타슈켄트 ${n}번 버스가 ${every}분마다 다녀요. 지금 어디에 있는지는 알 수 없어요.$now",
                    "Jadvalga ko‘ra Toshkentdagi ${bus(route.number)} har $every daqiqada keladi. Hozir qayerdaligini ayta olmayman.$now",
                )
            BusAsk.About.WHERE ->
                lang.pick(
                    "Tashkent ${name(route, lang).replaceFirstChar { it.lowercase() }}",
                    "타슈켄트 ${name(route, lang)}",
                    "Toshkentdagi ${name(route, lang)}",
                )
        }
    }

    fun unknown(number: String, lang: Lang): String =
        lang.pick(
            "Bus ${said(number)} is not in the official list of Tashkent routes.",
            "${said(number)}번 버스는 타슈켄트 공식 노선 목록에 없어요.",
            "Toshkent yo‘nalishlarining rasmiy ro‘yxatida ${bus(number)} yo‘q.",
        )

    fun noData(lang: Lang): String =
        lang.pick("I can't read the bus routes.", "버스 노선 자료를 읽을 수 없어요.", "Avtobus yo‘nalishlari ma’lumotini o‘qib bo‘lmadi.")

    fun looking(lang: Lang): String =
        lang.pick(
            "Point the camera at the number on the front of the bus. I can misread it, so ask the driver too.",
            "버스 앞쪽의 번호에 카메라를 맞춰 주세요. 잘못 읽을 수 있으니 기사님께도 물어보세요.",
            "Kamerani avtobusning old tomonidagi raqamga qarating. Xato o‘qishim mumkin, haydovchidan ham so‘rang.",
        )

    private fun time(minutes: Int, lang: Lang) = Clock.timeLabel(minutes / 60, minutes % 60, is24Hour = false, lang)
        // The Uzbek voice reads "05:35" as "zero five".
        .let { if (lang == Lang.UZ) it.removePrefix("0") else it }
}
