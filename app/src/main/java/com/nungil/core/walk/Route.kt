package com.nungil.core.walk

import com.nungil.contract.Lang
import com.nungil.core.lang.Josa
import com.nungil.core.lang.KoNumbers
import com.nungil.core.lang.Uz
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * One walking instruction. [maneuver] is where it is carried out: the step's first way point, which
 * is also the last way point of the step before (openrouteservice lists "Turn right" as the step that
 * starts at the turn). [pointIndex] is that way point's index in the route line.
 */
data class RouteStep(
    val instruction: String,
    val type: Int,
    val distanceM: Float,
    val maneuver: LatLon,
    val pointIndex: Int,
    /** The street it leads into, as the map writes it; empty when it has none. */
    val street: String = "",
)

data class Route(
    val steps: List<RouteStep>,
    val line: List<LatLon>,
    val totalM: Float,
    val destination: Place,
)

/** openrouteservice JSON: the request body and the answers we read (spec §1). */
object OrsJson {
    const val STRAIGHT_TYPE = 6
    const val ARRIVE_TYPE = 10
    const val DEPART_TYPE = 11

    /** Coordinates are longitude first. */
    fun routeRequest(from: LatLon, to: LatLon): String = JSONObject()
        .put("coordinates", JSONArray().put(JSONArray().put(from.lon).put(from.lat)).put(JSONArray().put(to.lon).put(to.lat)))
        .put("instructions", true)
        .put("instructions_format", "text")
        .put("language", "en")
        .put("units", "m")
        .put("preference", "shortest")
        .toString()

    /** Null when there is no feature or no line. */
    fun parseRoute(json: String, destination: Place): Route? = runCatching {
        val features = JSONObject(json).optJSONArray("features") ?: return null
        if (features.length() == 0) return null
        val feature = features.getJSONObject(0)
        val coords = feature.getJSONObject("geometry").getJSONArray("coordinates")
        val line = (0 until coords.length()).map { i ->
            val c = coords.getJSONArray(i)
            LatLon(c.getDouble(1), c.getDouble(0))
        }
        if (line.size < 2) return null
        val props = feature.getJSONObject("properties")
        val total = props.optJSONObject("summary")?.optDouble("distance", 0.0) ?: 0.0
        val steps = ArrayList<RouteStep>()
        val segments = props.optJSONArray("segments") ?: JSONArray()
        for (s in 0 until segments.length()) {
            val arr = segments.getJSONObject(s).optJSONArray("steps") ?: continue
            for (k in 0 until arr.length()) {
                val st = arr.getJSONObject(k)
                val wp = st.getJSONArray("way_points")
                val index = wp.getInt(0).coerceIn(0, line.lastIndex)
                steps.add(
                    RouteStep(
                        instruction = st.optString("instruction", ""),
                        type = st.optInt("type", -1),
                        distanceM = st.optDouble("distance", 0.0).toFloat(),
                        maneuver = line[index],
                        pointIndex = index,
                        street = st.optString("name", "").trim().takeIf { it != "-" }.orEmpty(),
                    ),
                )
            }
        }
        Route(steps, line, total.toFloat(), destination)
    }.getOrNull()

    /**
     * Candidates with their short name ("서울역"), not the long label ("South Korea Seoul Yongsan 서울역"),
     * because the name is what gets spoken. With [near], anything farther than [NEAR_KM] is dropped:
     * nobody walks to a Starbucks in Portugal.
     */
    fun parseGeocode(json: String, near: LatLon? = null): List<Place> = runCatching {
        val features = JSONObject(json).optJSONArray("features") ?: return emptyList()
        (0 until features.length()).mapNotNull { i ->
            val f = features.getJSONObject(i)
            val c = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: return@mapNotNull null
            if (c.length() < 2) return@mapNotNull null
            val props = f.optJSONObject("properties")
            val name = props?.optString("name", "").orEmpty().ifBlank { props?.optString("label", "").orEmpty() }
            val point = LatLon(c.getDouble(1), c.getDouble(0))
            when {
                name.isBlank() -> null
                near != null && Beacon.distanceMetres(near, point) > NEAR_KM * 1000 -> null
                else -> Place(name, point)
            }
        }
    }.getOrDefault(emptyList())

    /** The street of a reverse-geocode answer (spec §6), else the name of what is there; null when there is none. */
    fun parseReverse(json: String): String? = runCatching {
        val props = JSONObject(json).optJSONArray("features")?.optJSONObject(0)?.optJSONObject("properties") ?: return null
        props.optString("street", "").ifBlank { props.optString("name", "") }.ifBlank { null }
    }.getOrNull()

    /** Place search stays within walking reach of the user. */
    const val NEAR_KM = 20

    /** An empty body or a 403 "Quota exceeded" (the deprecated host) both count as failure. */
    fun isQuotaError(code: Int, body: String): Boolean = code == 403 && body.contains("Quota exceeded")
}

sealed interface Announcement {
    val text: String

    data class Prepare(override val text: String) : Announcement
    /** [side]: for the vibration; null for one that is neither left nor right. */
    data class Turn(override val text: String, val side: Side? = null) : Announcement
    data class Arrived(override val text: String) : Announcement
    data class OffRoute(override val text: String) : Announcement
    data class WrongWay(override val text: String) : Announcement
    data class Approach(override val text: String) : Announcement
    /** The streets of the route are done; the place itself is still a way off them. */
    data class RoadEnd(override val text: String) : Announcement
}

/**
 * Turn-by-turn guidance from GPS fixes (spec §4): prepare at 25 m, turn at 5 m, arrive within 15 m,
 * off route after three fixes more than 40 m from the line. Progress is measured along the route, so
 * a long GPS gap skips passed turns silently and a U-shaped street never confuses the next turn.
 */
class Navigator(private val route: Route, private val stepLengthM: Float?, private val lang: Lang) {
    private val origin = route.line.first()
    private val xy = route.line.map { project(it) }
    private val along = FloatArray(xy.size).also { a ->
        for (i in 1 until xy.size) a[i] = a[i - 1] + dist(xy[i - 1], xy[i])
    }
    private val guided = route.steps.filter { it.type != OrsJson.DEPART_TYPE && it.type != OrsJson.ARRIVE_TYPE && it.pointIndex > 0 }
    private var current = 0
    private var prepared = -1
    private var turned = -1
    private var farFixes = 0
    private val saidAt = HashMap<String, Long>()

    /** From the end of the line to the destination: the route ends on the street, the place may be off it. */
    private val endGap = Beacon.distanceMetres(route.line.last(), route.destination.point).toFloat()

    /** The farthest along the line the walker has been, and whether "walking away" was said since. */
    private var farthest = -1f
    private var wrongWaySaid = false
    private var behindFixes = 0
    private val approach = GoApproach().also { it.next(along.last() + endGap) }
    private var roadEnded = false

    var finished = false
        private set

    /** Progress along the route at the last fix on it, in metres (for the walker's speed). */
    var progressM = 0f
        private set

    /** Which side of the street the destination is on: against the direction of the route's last segment. */
    val side: Side? = if (route.line.size >= 2) GoMath.side(route.line[route.line.size - 2], route.line.last(), route.destination.point) else null

    fun update(nowMs: Long, at: LatLon, accuracyM: Float = 0f): Announcement? {
        if (finished) return null
        if (Beacon.distanceMetres(at, route.destination.point) <= ARRIVED_M) {
            finished = true
            return Announcement.Arrived(RoutePhrases.arrived(route.destination.name, lang, side) + RoutePhrases.onRoad(route.destination, lang))
        }
        val p = project(at)
        val (offLine, myAlong) = nearest(p)
        // From the end of the route to a place away from the street is not "off the route": a new route ends there too.
        if (roadEnded && Beacon.distanceMetres(at, route.destination.point) <= endGap + ARRIVED_M) {
            farFixes = 0
            return null
        }
        if (offLine > OFF_ROUTE_M) {
            farFixes++
            if (farFixes >= OFF_ROUTE_FIXES) {
                farFixes = 0
                return Announcement.OffRoute(RoutePhrases.offRoute(lang))
            }
            return null
        }
        farFixes = 0
        progressM = myAlong
        wrongWay(myAlong, accuracyM)?.let { return it }
        // Skip turns already behind the walker (a long GPS gap), silently.
        while (current < guided.size && along[guided[current].pointIndex] < myAlong - TURN_M) current++
        turn(nowMs, myAlong)?.let { return it }
        if (!roadEnded && endGap > ARRIVED_M && along.last() - myAlong <= ROAD_END_M && current >= guided.size) {
            roadEnded = true
            return Announcement.RoadEnd(RoutePhrases.roadEnd(route.destination.name, endGap, side, lang))
        }
        // After the last turn too: the destination on the way in.
        val remaining = max(0f, along.last() - myAlong) + endGap
        if (approach.next(remaining) != null) {
            return Announcement.Approach(RoutePhrases.approach(route.destination.name, remaining, side, lang) + RoutePhrases.onRoad(route.destination, lang))
        }
        return null
    }

    /**
     * Walking back along the route, still on it (spec §4): [WRONG_WAY_FIXES] fixes in a row at least
     * [WRONG_WAY_M], or twice the fix's [accuracyM], behind the farthest point reached. One fix that far back is
     * jitter (±8 m swings 16 m); more than [WRONG_WAY_SNAP_M] back is the GPS putting the walker on an earlier
     * part of a route that comes back along the street, not a walker who turned. Said once, and again only after
     * the farthest point is regained.
     */
    private fun wrongWay(myAlong: Float, accuracyM: Float): Announcement? {
        if (myAlong >= farthest) {
            farthest = myAlong
            wrongWaySaid = false
            behindFixes = 0
            return null
        }
        val behind = farthest - myAlong
        if (behind < max(WRONG_WAY_M, 2 * accuracyM) || behind > WRONG_WAY_SNAP_M) {
            behindFixes = 0
            return null
        }
        behindFixes++
        if (wrongWaySaid || behindFixes < WRONG_WAY_FIXES) return null
        wrongWaySaid = true
        return Announcement.WrongWay(RoutePhrases.wrongWay(lang))
    }

    /**
     * The next turn's announcement at [myAlong], if one is due. "In 20 metres …" is not said twice within [REPEAT_MS];
     * a "now" always is: two left turns 10 m apart are the same words, and the second was lost with its vibration.
     */
    private fun turn(nowMs: Long, myAlong: Float): Announcement? {
        if (current >= guided.size) return null
        val step = guided[current]
        val ahead = max(0f, along[step.pointIndex] - myAlong)
        val announcement = when {
            ahead <= TURN_M && turned != current -> {
                turned = current
                current++
                Announcement.Turn(RoutePhrases.turn(step, lang), GoMath.turnSide(step.type))
            }
            ahead <= PREPARE_M && ahead > TURN_M && prepared != current -> {
                prepared = current
                Announcement.Prepare(RoutePhrases.prepare(step, ahead, stepLengthM, lang))
            }
            else -> null
        } ?: return null
        if (announcement is Announcement.Turn) return announcement
        val last = saidAt[announcement.text]
        if (last != null && nowMs - last < REPEAT_MS) return null
        saidAt[announcement.text] = nowMs
        return announcement
    }

    /**
     * What the Go screen shows, without changing guidance state: the next turn point (or the destination
     * after the last turn), its instruction, the distance to it and the distance left along the route.
     */
    fun peek(at: LatLon): GoState {
        val (_, myAlong) = nearest(project(at))
        var i = current
        while (i < guided.size && along[guided[i].pointIndex] < myAlong - TURN_M) i++
        val remaining = max(0f, along.last() - myAlong) + Beacon.distanceMetres(route.line.last(), route.destination.point).toFloat()
        if (i >= guided.size) {
            val d = Beacon.distanceMetres(at, route.destination.point).toFloat()
            return GoState(route.destination.point, RoutePhrases.headTo(route.destination.name, lang), d, max(d, 0f), final = true)
        }
        val step = guided[i]
        return GoState(step.maneuver, RoutePhrases.display(step, lang), max(0f, along[step.pointIndex] - myAlong), remaining)
    }

    /** The turns still ahead of [at], each with the metres from the one before it (the first from [at]). */
    fun upcoming(at: LatLon): List<Pair<RouteStep, Float>> {
        var from = nearest(project(at)).second
        return guided.filter { it.type != OrsJson.STRAIGHT_TYPE && along[it.pointIndex] > from + TURN_M }.map { step ->
            (step to along[step.pointIndex] - from).also { from = along[step.pointIndex] }
        }
    }

    /**
     * Where to head now, for the direction said every 10 s: the point [AHEAD_M] further along the route, so a
     * walker who drifted off it is pointed back to it. Never past the next turn before its "now" (5 m before
     * it): that would point through the corner building. The destination once the route ends within reach.
     */
    fun aheadPoint(at: LatLon): LatLon {
        val (_, myAlong) = nearest(project(at))
        val nextTurn = guided.firstOrNull { along[it.pointIndex] > myAlong + TURN_M }?.let { along[it.pointIndex] }
        val ahead = myAlong + AHEAD_M
        if (nextTurn == null && ahead >= along.last()) return route.destination.point
        return pointAt(minOf(ahead, nextTurn ?: along.last()))
    }

    /** The point [s] metres along the route line. */
    private fun pointAt(s: Float): LatLon {
        val last = route.line.size - 2
        for (i in 0..last) {
            if (s > along[i + 1] && i < last) continue
            val length = along[i + 1] - along[i]
            val t = if (length <= 0f) 0.0 else ((s - along[i]) / length).toDouble().coerceIn(0.0, 1.0)
            val a = route.line[i]
            val b = route.line[i + 1]
            return LatLon(a.lat + (b.lat - a.lat) * t, a.lon + (b.lon - a.lon) * t)
        }
        return route.line.last()
    }

    /** Distance to the line and progress along it, in metres. */
    private fun nearest(p: DoubleArray): Pair<Float, Float> {
        var best = Float.MAX_VALUE
        var bestAlong = 0f
        for (i in 0 until xy.size - 1) {
            val a = xy[i]
            val b = xy[i + 1]
            val dx = b[0] - a[0]
            val dy = b[1] - a[1]
            val len2 = dx * dx + dy * dy
            val t = if (len2 == 0.0) 0.0 else (((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / len2).coerceIn(0.0, 1.0)
            val qx = a[0] + t * dx
            val qy = a[1] + t * dy
            val d = sqrt((p[0] - qx) * (p[0] - qx) + (p[1] - qy) * (p[1] - qy)).toFloat()
            if (d < best) {
                best = d
                bestAlong = along[i] + (t * sqrt(len2)).toFloat()
            }
        }
        return best to bestAlong
    }

    private fun project(p: LatLon): DoubleArray = doubleArrayOf(
        (p.lon - origin.lon) * cos(Math.toRadians(origin.lat)) * METRES_PER_DEG_LON,
        (p.lat - origin.lat) * METRES_PER_DEG_LAT,
    )

    private fun dist(a: DoubleArray, b: DoubleArray): Float =
        sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1])).toFloat()

    companion object {
        const val PREPARE_M = 25f
        const val TURN_M = 5f
        const val ARRIVED_M = 15.0

        /** The most that counts as arrived when the fix is rough, and the roughest fix to guide by at all. */
        const val ARRIVED_ROUGH_M = 30.0
        const val MAX_ACCURACY_M = 50f

        /** This near the end of the line the streets are done. */
        const val ROAD_END_M = 8f

        /**
         * How near counts as arrived with a fix good to [accuracyM]: without a limit a fix good to 120 m said "you have
         * arrived" 90 m away. Null when the fix is too rough to tell.
         */
        fun arrivalRadius(accuracyM: Float): Double? =
            if (accuracyM > MAX_ACCURACY_M) null else accuracyM.toDouble().coerceIn(ARRIVED_M, ARRIVED_ROUGH_M)
        const val OFF_ROUTE_M = 40f
        const val OFF_ROUTE_FIXES = 3
        const val REPEAT_MS = 10_000L

        /** This far back from the farthest point reached, still on the route, is walking the wrong way (spec §4). */
        const val WRONG_WAY_M = 15f
        const val WRONG_WAY_FIXES = 3

        /** How far ahead on the route the direction every 10 s points: about 20 s of walking. */
        const val AHEAD_M = 20f
        const val WRONG_WAY_SNAP_M = 60f
        private const val METRES_PER_DEG_LAT = 110_540.0
        private const val METRES_PER_DEG_LON = 111_320.0
    }
}

/**
 * One screenful of Go-mode direction: where the arrow points and what to show under it. [final]: the target is
 * the destination, no turn is left.
 */
data class GoState(val target: LatLon, val instruction: String, val toTargetM: Float, val remainingM: Float, val final: Boolean = false)

/** The side of the street a place is on, as the walker faces along the route. */
enum class Side { LEFT, RIGHT }

/** Arrow angle for the Go screen: the target's bearing relative to where the phone points, -180..180 (0 = straight ahead). */
object GoMath {
    fun arrowDeg(here: LatLon, target: LatLon, headingDeg: Float): Float {
        var rel = (Beacon.bearingDeg(here, target) - headingDeg).toFloat() % 360f
        if (rel > 180f) rel -= 360f
        if (rel <= -180f) rel += 360f
        return rel
    }

    /** The way an openrouteservice turn type goes; null for straight on, a roundabout and the ends of the route. */
    fun turnSide(type: Int): Side? = when (type) {
        0, 2, 4, 12 -> Side.LEFT
        1, 3, 5, 13 -> Side.RIGHT
        else -> null
    }

    /**
     * Which side of the line from [from] to [to] (walked that way) [point] is on; null within [SIDE_MIN_M] of the
     * line, where "left" or "right" would be a guess.
     */
    fun side(from: LatLon, to: LatLon, point: LatLon): Side? {
        val k = cos(Math.toRadians(to.lat)) * METRES_PER_DEG_LON
        val dx = (to.lon - from.lon) * k
        val dy = (to.lat - from.lat) * METRES_PER_DEG_LAT
        val vx = (point.lon - to.lon) * k
        val vy = (point.lat - to.lat) * METRES_PER_DEG_LAT
        val length = sqrt(dx * dx + dy * dy)
        if (length == 0.0) return null
        val cross = dx * vy - dy * vx
        if (kotlin.math.abs(cross) / length <= SIDE_MIN_M) return null
        return if (cross > 0) Side.LEFT else Side.RIGHT
    }

    const val SIDE_MIN_M = 3.0
    private const val METRES_PER_DEG_LAT = 110_540.0
    private const val METRES_PER_DEG_LON = 111_320.0
}

/** At most one new route request every 30 s, and none for 60 s after a 429 (spec §4, §6). */
class RerouteGate {
    private var lastAt = Long.MIN_VALUE / 2
    private var blockedUntil = Long.MIN_VALUE / 2

    fun allow(nowMs: Long): Boolean {
        if (nowMs < blockedUntil || nowMs - lastAt < COOLDOWN_MS) return false
        lastAt = nowMs
        return true
    }

    fun tooManyRequests(nowMs: Long) {
        blockedUntil = nowMs + BACKOFF_MS
    }

    companion object {
        const val COOLDOWN_MS = 30_000L
        const val BACKOFF_MS = 60_000L
    }
}

/** What navigation says. English uses openrouteservice's own instruction; Korean uses the turn type. */
object RoutePhrases {
    const val ATTRIBUTION = "Routing by openrouteservice, map data from OpenStreetMap contributors."

    private val EN = mapOf(
        0 to "turn left", 1 to "turn right", 2 to "turn sharp left", 3 to "turn sharp right",
        4 to "bear left", 5 to "bear right", 6 to "go straight", 7 to "enter the roundabout",
        8 to "leave the roundabout", 9 to "turn around", 10 to "you have arrived", 11 to "start walking",
        12 to "keep left", 13 to "keep right",
    )
    private val KO = mapOf(
        0 to "왼쪽으로 도세요", 1 to "오른쪽으로 도세요", 2 to "왼쪽으로 크게 도세요", 3 to "오른쪽으로 크게 도세요",
        4 to "왼쪽으로 살짝 도세요", 5 to "오른쪽으로 살짝 도세요", 6 to "직진하세요", 7 to "로터리로 들어가세요",
        8 to "로터리에서 나가세요", 9 to "뒤로 돌아가세요", 10 to "도착했어요", 11 to "출발하세요",
        12 to "왼쪽 길로 가세요", 13 to "오른쪽 길로 가세요",
    )

    private val UZ = mapOf(
        0 to "chapga buriling", 1 to "o‘ngga buriling", 2 to "chapga keskin buriling", 3 to "o‘ngga keskin buriling",
        4 to "biroz chapga buriling", 5 to "biroz o‘ngga buriling", 6 to "to‘g‘ri yuring", 7 to "aylanma yo‘lga kiring",
        8 to "aylanma yo‘ldan chiqing", 9 to "orqaga buriling", 10 to "yetib keldingiz", 11 to "yurishni boshlang",
        12 to "chap tomondan yuring", 13 to "o‘ng tomondan yuring",
    )

    fun typePhrase(type: Int, lang: Lang): String = when (lang) {
        Lang.EN -> EN[type] ?: "continue"
        Lang.KO -> KO[type] ?: "계속 가세요"
        Lang.UZ -> UZ[type] ?: "yo‘lda davom eting"
    }

    /** English instruction, or the type phrase when the instruction is empty. */
    private fun what(step: RouteStep, lang: Lang): String =
        if (lang == Lang.EN && step.instruction.isNotBlank()) step.instruction.trim().trimEnd('.') else typePhrase(step.type, lang)

    /** Metres rounded to 5 m, never 0; or steps when the step length is known. */
    fun distance(metres: Float, stepLengthM: Float?, lang: Lang): String {
        if (stepLengthM != null) {
            val n = StepLength.steps(metres, stepLengthM)
            return lang.pick(if (n == 1) "1 step" else "$n steps", KoNumbers.count(n, "걸음"), "$n qadam")
        }
        val m = max(5, (metres / 5f).roundToInt() * 5)
        return lang.pick("$m metres", "${m}미터", "$m metr")
    }

    fun prepare(step: RouteStep, metres: Float, stepLengthM: Float?, lang: Lang): String {
        val d = distance(metres, stepLengthM, lang)
        return lang.pick(
            "In $d, ${what(step, lang).replaceFirstChar { it.lowercase() }}.",
            "$d 앞에서 ${typePhrase(step.type, lang)}.",
            "${d}dan keyin ${typePhrase(step.type, lang)}${into(step)}.",
        )
    }

    /** ", Amir Temur shoh ko‘chasi" after an Uzbek turn. Only in Latin letters: the Uzbek voice reads no others. */
    private fun into(step: RouteStep): String =
        if (step.street.any { it in 'a'..'z' } && step.street.none { it.code in 0x400..0x4FF }) ", ${step.street}" else ""

    fun turn(step: RouteStep, lang: Lang): String =
        lang.pick(
            "${typePhrase(step.type, lang).replaceFirstChar { it.uppercase() }} now.",
            "지금 ${typePhrase(step.type, lang)}.",
            "Hozir ${typePhrase(step.type, lang)}.",
        )

    fun arrived(name: String, lang: Lang, side: Side? = null): String = when {
        lang == Lang.UZ && side != null -> "Yetib keldingiz: $name, ${sideUz(side)} tomoningizda."
        lang == Lang.UZ -> "Yetib keldingiz: $name."
        lang == Lang.KO && side != null -> "${name}에 도착했어요. ${sideKo(side)}에 있어요."
        lang == Lang.KO -> "${name}에 도착했어요."
        side != null -> "You have arrived at $name, on your ${sideEn(side)}."
        else -> "You have arrived at $name."
    }

    /** Added on the way in and on arrival; empty for a place that is not on the road. */
    fun onRoad(place: Place, lang: Lang): String = when {
        !place.onRoad -> ""
        lang == Lang.UZ -> " Xaritada u yo‘lning o‘zida belgilangan. Yo‘lakda turing."
        lang == Lang.KO -> " 지도에는 차도 위로 표시돼 있어요. 인도에 계세요."
        else -> " The map marks it on the road. Stay on the sidewalk."
    }

    /** "Seoul Station in 50 metres, on your right." (spec §5) */
    fun approach(name: String, metres: Float, side: Side?, lang: Lang): String {
        val d = WalkPhrases.far(metres.toDouble(), lang)
        if (lang == Lang.UZ) return "$d qoldi: $name" + (side?.let { ", ${sideUz(it)} tomoningizda" } ?: "") + "."
        if (lang == Lang.KO) return "$d 앞${side?.let { " ${sideKo(it)}" } ?: ""}에 ${Josa.iGa(name)} 있어요."
        return "$name in $d" + (side?.let { ", on your ${sideEn(it)}" } ?: "") + "."
    }

    /** The route ends on the street and the place is [metres] further, off it. */
    fun roadEnd(name: String, metres: Float, side: Side?, lang: Lang): String {
        val d = WalkPhrases.far(metres.toDouble(), lang)
        if (lang == Lang.UZ) return "Yo‘l shu yerda tugaydi. $name yana $d narida" + (side?.let { ", ${sideUz(it)} tomoningizda" } ?: "") + "."
        if (lang == Lang.KO) return "길은 여기서 끝나요. ${name}까지 $d 더 가야 해요" + (side?.let { ", ${sideKo(it)}이에요" } ?: "") + "."
        return "The route ends here. $name is $d further" + (side?.let { ", on your ${sideEn(it)}" } ?: "") + "."
    }

    /** No fix for a while: nothing about the way can be said until there is one. */
    fun gpsLost(lang: Lang): String =
        lang.pick(
            "I lost the GPS signal. I can't guide you until it is back.",
            "GPS 신호가 끊겼어요. 다시 잡힐 때까지 길을 안내할 수 없어요.",
            "GPS signali yo‘qoldi. U qaytmaguncha yo‘l ko‘rsata olmayman.",
        )

    fun gpsBack(lang: Lang): String =
        lang.pick("GPS is back, I guide you again.", "GPS가 다시 잡혔어요. 계속 안내할게요.", "GPS qaytdi, yana yo‘l ko‘rsataman.")

    fun wrongWay(lang: Lang): String =
        lang.pick(
            "You are walking away from the route. Turn around.",
            "경로에서 멀어지고 있어요. 뒤로 돌아가세요.",
            "Yo‘nalishdan uzoqlashyapsiz. Orqaga buriling.",
        )

    /** "Next, turn right onto Park Road in 80 metres." / after the last turn "Next, Seoul Station in 80 metres." */
    fun next(state: GoState, name: String, lang: Lang): String {
        val d = WalkPhrases.far(state.toTargetM.toDouble(), lang)
        if (lang == Lang.UZ) return if (state.final) "Keyingisi: ${d}dan keyin $name." else "Keyingisi: ${d}dan keyin ${state.instruction.replaceFirstChar { it.lowercase() }}."
        if (lang == Lang.KO) return if (state.final) "다음은 $d 앞 ${name}이에요." else "다음은 $d 후 ${state.instruction}."
        val what = if (state.final) name else state.instruction.replaceFirstChar { it.lowercase() }
        return "Next, $what in $d."
    }

    /** [name] null: the next turn; else the destination (after the last turn, or by beacon). */
    fun whichWay(clock: Int, metres: Float, name: String?, lang: Lang): String {
        val d = WalkPhrases.far(metres.toDouble(), lang)
        if (lang == Lang.UZ) return "${name ?: "Keyingi burilish"} soat $clock yo‘nalishida, $d."
        if (lang == Lang.KO) return if (name == null) "다음 갈림길은 ${clock}시 방향, ${d}예요." else "${Josa.eunNeun(name)} ${clock}시 방향, ${d}예요."
        return if (name == null) "The next turn is at $clock o'clock, $d." else "$name is at $clock o'clock, $d."
    }

    /** The direction said every 10 s, so the walker stays on the way: "Go at 2 o'clock." / "Go straight ahead." */
    fun goClock(clock: Int, lang: Lang): String = when {
        lang == Lang.UZ && clock == 12 -> "To‘g‘riga yuring."
        lang == Lang.UZ -> "Soat $clock yo‘nalishida yuring."
        lang == Lang.KO && clock == 12 -> "앞으로 곧장 가세요."
        lang == Lang.KO -> "${clock}시 방향으로 가세요."
        clock == 12 -> "Go straight ahead."
        else -> "Go at $clock o'clock."
    }

    fun noHeading(lang: Lang): String =
        lang.pick(
            "I can't tell the direction yet. Hold the phone up and ask again.",
            "아직 방향을 알 수 없어요. 휴대폰을 세워 들고 다시 물어봐 주세요.",
            "Yo‘nalishni hali ayta olmayman. Telefonni tik ushlab, qayta so‘rang.",
        )

    fun noRouteRunning(lang: Lang): String =
        lang.pick(
            "No route is running. Say go to, and a place.",
            "안내 중인 경로가 없어요. 어디로 가자고 말해 주세요.",
            "Hozir yo‘l ko‘rsatilmayapti. Qayerga borishni ayting.",
        )

    fun gpsWeak(lang: Lang): String =
        lang.pick(
            "The GPS signal is weak, directions may be off.",
            "GPS 신호가 약해서 안내가 정확하지 않을 수 있어요.",
            "GPS signali kuchsiz, yo‘nalish noaniq bo‘lishi mumkin.",
        )

    /** "You are on Sejong-daero, near Seoul Station." [near]: a saved place or the destination within 300 m. */
    fun whereAmI(street: String, near: String?, lang: Lang): String = when {
        lang == Lang.UZ && near != null -> "Siz turgan ko‘cha: $street, $near yaqinida."
        lang == Lang.UZ -> "Siz turgan ko‘cha: $street."
        lang == Lang.KO && near != null -> "지금 ${street}에 있어요, $near 근처예요."
        lang == Lang.KO -> "지금 ${street}에 있어요."
        near != null -> "You are on $street, near $near."
        else -> "You are on $street."
    }

    fun cannotLookUp(lang: Lang): String =
        lang.pick("I can't look up the street now.", "지금은 거리 이름을 찾을 수 없어요.", "Hozir ko‘cha nomini aniqlay olmayman.")

    fun updatesOff(lang: Lang): String =
        lang.pick(
            "Minute updates off. Ask how far any time.",
            "1분마다 안내를 껐어요. 언제든 얼마나 남았는지 물어보세요.",
            "Har daqiqalik xabarlar o‘chirildi. Qancha qoldi deb istalgan payt so‘rang.",
        )

    fun updatesOn(lang: Lang): String =
        lang.pick("Minute updates on.", "1분마다 안내를 켰어요.", "Har daqiqalik xabarlar yoqildi.")

    private fun sideEn(side: Side) = if (side == Side.RIGHT) "right" else "left"

    private fun sideUz(side: Side) = if (side == Side.RIGHT) "o‘ng" else "chap"

    private fun sideKo(side: Side) = if (side == Side.RIGHT) "오른쪽" else "왼쪽"

    fun offRoute(lang: Lang): String =
        lang.pick("Off the route, finding a new one.", "경로를 벗어났어요. 새 경로를 찾을게요.", "Yo‘ldan chiqib ketdingiz, yangisini topaman.")

    fun unavailable(lang: Lang): String =
        lang.pick(
            "Route is not available, guiding you by direction.",
            "경로를 찾을 수 없어서 방향으로 안내할게요.",
            "Yo‘l topilmadi, yo‘nalish bo‘yicha olib boraman.",
        )

    fun notSetUp(lang: Lang): String =
        lang.pick(
            "Navigation is not set up, guiding you by direction.",
            "길 안내가 설정되지 않아서 방향으로 안내할게요.",
            "Navigatsiya sozlanmagan, yo‘nalish bo‘yicha olib boraman.",
        )

    fun noRoute(lang: Lang): String =
        lang.pick("I could not find a walking route there.", "그곳으로 가는 걷는 길을 찾지 못했어요.", "U yerga piyoda yo‘l topa olmadim.")

    fun started(name: String, totalM: Float, lang: Lang): String {
        val d = WalkPhrases.far(totalM.toDouble(), lang)
        return lang.pick("Guiding you to $name, $d.", "${name}까지 $d 안내할게요.", "${Uz.ga(name)} olib boraman, $d.")
    }

    /** The next instruction as shown on screen: openrouteservice's English text, or the turn in Korean. */
    fun display(step: RouteStep, lang: Lang): String =
        if (lang == Lang.EN && step.instruction.isNotBlank()) step.instruction.trim().trimEnd('.')
        else typePhrase(step.type, lang).replaceFirstChar { it.uppercase() } + if (lang == Lang.UZ) into(step) else ""

    /** "In 40 metres · 240 metres left" / "40미터 후 · 240미터 남았어요" */
    fun goDistance(toTargetM: Float, remainingM: Float, lang: Lang): String {
        val next = WalkPhrases.far(toTargetM.toDouble(), lang)
        val left = WalkPhrases.far(remainingM.toDouble(), lang)
        return lang.pick("In $next · $left left", "$next 후 · $left 남았어요", "${next}dan keyin · $left qoldi")
    }

    /** "less than a minute" under 45 s, "about 6 minutes", "about 1 hour 20 minutes" (spec §1). */
    fun timeLeft(seconds: Float, lang: Lang): String {
        if (seconds < LESS_THAN_A_MINUTE_S) return lang.pick("less than a minute", "1분도 안 걸려요", "bir daqiqadan kam")
        val minutes = (seconds / 60f).roundToInt().coerceAtLeast(1)
        val h = minutes / 60
        val m = minutes % 60
        if (lang == Lang.UZ) return "taxminan " + listOfNotNull("$h soat".takeIf { h > 0 }, "$m daqiqa".takeIf { m > 0 }).joinToString(" ")
        if (lang == Lang.KO) return if (h == 0) "약 ${m}분" else if (m == 0) "약 ${h}시간" else "약 ${h}시간 ${m}분"
        fun unit(n: Int, one: String) = if (n == 1) "1 $one" else "$n ${one}s"
        return "about " + when {
            h == 0 -> unit(m, "minute")
            m == 0 -> unit(h, "hour")
            else -> unit(h, "hour") + " " + unit(m, "minute")
        }
    }

    /** The minute update: "350 metres left, about 6 minutes." By beacon the distance is a straight line. */
    fun progress(remainingM: Float, seconds: Float, straight: Boolean, lang: Lang): String {
        val d = WalkPhrases.far(remainingM.toDouble(), lang)
        val t = timeLeft(seconds, lang)
        return when {
            lang == Lang.UZ && straight -> "To‘g‘ri chiziq bo‘ylab $d, $t."
            lang == Lang.UZ -> "$d qoldi, $t."
            lang == Lang.KO && straight -> "직선으로 $d, $t."
            lang == Lang.KO -> "$d 남았어요, $t."
            straight -> "$d in a straight line, $t."
            else -> "$d left, $t."
        }
    }

    /** On the screen under the distances: "About 6 minutes · arriving 14:35". */
    fun arrival(seconds: Float, hour: Int, minute: Int, lang: Lang): String {
        val at = "%d:%02d".format(java.util.Locale.ROOT, hour, minute)
        return timeLeft(seconds, lang).replaceFirstChar { it.uppercase() } + " · " + lang.pick("arriving $at", "$at 도착", "$at da yetasiz")
    }

    /**
     * The whole route: what is left, then every turn of [turns] (Navigator.upcoming) with the metres before it, at most
     * [MAX_TURNS_SAID], for a walker who wants to know the way before walking it.
     */
    fun overview(turns: List<Pair<RouteStep, Float>>, name: String, remainingM: Float, seconds: Float, lang: Lang): String {
        val n = turns.size
        val count = lang.pick(if (n == 0) "No turns." else if (n == 1) "1 turn." else "$n turns.", if (n == 0) "갈림길은 없어요." else "갈림길 ${n}개예요.", if (n == 0) "Burilish yo‘q." else "$n ta burilish.")
        val said = turns.take(MAX_TURNS_SAID).map { (step, metres) ->
            val d = WalkPhrases.far(metres.toDouble(), lang)
            val what = display(step, lang).replaceFirstChar { it.lowercase() }
            lang.pick("In $d, $what.", "$d 후 $what.", "${d}dan keyin $what.")
        }
        val more = n - MAX_TURNS_SAID
        val end = if (more > 0) {
            lang.pick("And $more more.", "그리고 ${more}개 더 있어요.", "Va yana $more ta burilish.")
        } else {
            val d = WalkPhrases.far((remainingM - turns.sumOf { it.second.toDouble() }).coerceAtLeast(0.0), lang)
            lang.pick("Then $name in $d.", "그다음 $d 후 $name.", "So‘ng ${d}dan keyin $name.")
        }
        return (listOf(progress(remainingM, seconds, straight = false, lang), count) + said + end).joinToString(" ")
    }

    const val MAX_TURNS_SAID = 6

    /** A new route after leaving the old one, or the first one after the network came back; [next] is said after it. */
    fun newRoute(next: String, lang: Lang): String = lang.pick("New route. ", "새 경로예요. ", "Yangi yo‘l topildi. ") + next

    fun locationOff(lang: Lang): String =
        lang.pick(
            "Location is switched off in the phone. Switch it on, then come back.",
            "휴대폰 위치 기능이 꺼져 있어요. 켠 다음 돌아와 주세요.",
            "Telefonda joylashuv o‘chirilgan. Uni yoqing, keyin shu yerga qayting.",
        )

    fun noFixYet(lang: Lang): String =
        lang.pick(
            "I still don't know where you are. Go outside or near a window.",
            "아직 위치를 찾지 못했어요. 밖이나 창가로 가 주세요.",
            "Joylashuv hali aniqlanmadi. Ochiq joyga yoki deraza yoniga boring.",
        )

    /** After "Saved this place as home." when the fix was poor. */
    fun roughly(accuracyM: Float, lang: Lang): String {
        val d = WalkPhrases.far(accuracyM.toDouble(), lang)
        return lang.pick(" It may be off by $d.", " $d 정도 틀릴 수 있어요.", " Xatolik $d gacha bo‘lishi mumkin.")
    }

    private const val LESS_THAN_A_MINUTE_S = 45f

    fun whereTo(lang: Lang): String = lang.pick("Where to?", "어디로 갈까요?", "Qayerga boramiz?")

    fun headTo(name: String, lang: Lang): String =
        lang.pick("Head to $name", "${WalkPhrases.euro(name)} 가세요", "$name tomonga yuring")

    fun navigationStopped(lang: Lang): String =
        lang.pick("Navigation stopped.", "길 안내를 멈췄어요.", "Yo‘l ko‘rsatish to‘xtatildi.")

    fun attribution(lang: Lang): String =
        lang.pick(ATTRIBUTION, "경로 제공 openrouteservice, 지도 데이터 OpenStreetMap 기여자.", "Yo‘nalish: openrouteservice, xarita ma’lumotlari: OpenStreetMap ishtirokchilari.")

    /** Geocode confirmation: "Seoul Station, 400 metres away. Say yes to go." With [more] places, also how to hear the next. */
    fun confirm(label: String, metres: Double, lang: Lang, more: Boolean = false): String {
        val d = WalkPhrases.far(metres, lang)
        if (lang == Lang.UZ) return "$label, $d. Borish uchun ha deng" + if (more) ", boshqasi uchun keyingisi deng." else "."
        return if (lang == Lang.KO) {
            if (more) "$label, $d 거리예요. 가려면 네, 다른 곳은 다음이라고 말해 주세요." else "$label, $d 거리예요. 가려면 네라고 말해 주세요."
        } else {
            if (more) "$label, $d away. Say yes to go, or next for another place." else "$label, $d away. Say yes to go."
        }
    }

    /** A place that exists but is out of walking reach: say so instead of "I could not find that place". */
    fun tooFar(name: String, metres: Double, lang: Lang): String {
        val d = WalkPhrases.far(metres, lang)
        return lang.pick(
            "$name is $d away. That is too far to walk.",
            "${name}까지 ${d}예요. 걸어가기에는 너무 멀어요.",
            "${name}gacha $d. Piyoda borish uchun juda uzoq.",
        )
    }

    /** The place search did not answer (no network, or the day's quota is used up): not "no such place". */
    fun searchUnavailable(lang: Lang): String =
        lang.pick(
            "Place search is not available right now. Try again later.",
            "지금은 장소를 검색할 수 없어요. 잠시 후에 다시 해 주세요.",
            "Hozir joy qidirib bo‘lmayapti. Birozdan keyin urinib ko‘ring.",
        )

    fun noSavedHome(lang: Lang): String =
        lang.pick(
            "No place is saved as home yet. When you are there, say: save this place as home.",
            "아직 집으로 저장된 곳이 없어요. 집에 있을 때 '여기를 집으로 저장해 줘'라고 말해 주세요.",
            "Uyingiz hali saqlanmagan. Uyda turganingizda buni uy deb saqla deng.",
        )

    /** Every place found, numbered: "1: Bus Terminal, 400 metres. 2: … Say the number." */
    fun options(places: List<Pair<String, Double>>, lang: Lang): String {
        val list = places.mapIndexed { i, (name, metres) ->
            lang.pick(
                "${i + 1}: $name, ${WalkPhrases.far(metres, lang)}.",
                "${i + 1}번, $name, ${WalkPhrases.far(metres, lang)}.",
                "${i + 1}: $name, ${WalkPhrases.far(metres, lang)}.",
            )
        }.joinToString(" ")
        return lang.pick("$list Say the number.", "$list 번호를 말해 주세요.", "$list Raqamini ayting.")
    }

    fun askAgain(lang: Lang): String =
        lang.pick("Say yes to go, or next.", "가려면 네, 다른 곳은 다음이라고 말해 주세요.", "Borish uchun ha, boshqasi uchun keyingisi deng.")

    fun noMorePlaces(lang: Lang): String =
        lang.pick("No more places. Where to?", "더 찾은 곳이 없어요. 어디로 갈까요?", "Boshqa joy yo‘q. Qayerga boramiz?")

    fun isYes(text: String): Boolean = GoAnswer.of(text) == GoAnswer.Yes

    fun isNo(text: String): Boolean = GoAnswer.of(text) == GoAnswer.Next
}

/**
 * What the user answers when a found place is read out. Only a whole answer counts ("yes please",
 * "not that one", "the second one"): "OK Mart" or "North Station" is another place, not a yes or a no.
 */
sealed interface GoAnswer {
    data object Yes : GoAnswer

    /** "no", "next": the next place found. */
    data object Next : GoAnswer

    /** "the second one": [index] counts from 0. */
    data class Pick(val index: Int) : GoAnswer

    /** "what are the options", "list them": read every place found. */
    data object Options : GoAnswer

    /** Not an answer; most likely another place. */
    data class Other(val text: String) : GoAnswer

    companion object {
        private val YES = setOf(
            "yes", "yeah", "yep", "yup", "ya", "yah", "ok", "okay", "sure", "correct", "go", "start",
            "네", "예", "응", "그래", "좋아", "좋아요", "가자", "맞아", "맞아요",
        )
        private val NO = setOf(
            "no", "nope", "nah", "next", "another", "other", "skip", "wrong", "not",
            "아니", "아니요", "아니야", "아니오", "다음", "다른",
        )
        private val FILLERS = setOf(
            "please", "that", "this", "one", "it", "the", "there", "thanks", "thank", "you", "lets", "let", "s", "is", "do",
            "곳", "거", "걸로", "으로", "로",
        )
        private val PICK_FILLERS = setOf(
            "number", "place", "option", "result", "choice", "to", "take", "me", "choose", "pick", "select", "want", "i", "would", "like", "a",
            "번", "번째", "것", "것으로", "거로", "걸", "곳으로", "해줘", "주세요", "줘", "할게", "할게요", "선택", "요",
        )
        /** What may follow "두 번째": "두 번째로", "두 번째 걸로 해 줘". */
        private val KO_ENDINGS = listOf("", "로", "요", "이요", "거", "것", "거요", "걸로", "거로", "것으로", "곳", "곳으로", "곳이요")
            .flatMap { listOf(it, it + "해줘", it + "해주세요", it + "할게요", it + "가줘") }.toSet()
        private val OPTIONS = setOf("options", "option", "choices", "list", "results", "all", "목록", "전부", "모두")
        private val OPTION_FILLERS = setOf(
            "show", "me", "what", "are", "the", "available", "my", "them", "of", "read", "tell", "say", "which", "ones",
            "there", "is", "please", "보여", "줘", "알려",
        )
        private val ORDINALS = listOf(
            setOf("first", "1st", "첫번째", "첫째"),
            setOf("second", "2nd", "두번째", "둘째"),
            setOf("third", "3rd", "세번째", "셋째"),
        )
        private val NUMBERS = listOf(
            setOf("one", "1", "하나", "일번", "1번"),
            setOf("two", "2", "둘", "이번", "2번"),
            setOf("three", "3", "셋", "삼번", "3번"),
        )

        fun of(text: String): GoAnswer {
            val clean = text.trim().trimEnd('.', '!', '?', ',').trim()
            val words = clean.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return Other(clean)
            val joined = words.joinToString("")
            // "The second one", not "Second City Hospital": that is another place.
            ORDINALS.forEachIndexed { i, names ->
                if (names.any { joined.startsWith(it) && joined.removePrefix(it) in KO_ENDINGS } || words.any { it in names } && words.all { it in names || it in PICK_FILLERS || it in FILLERS || it in YES }) return Pick(i)
            }
            // "two", "number two": a bare number, not a place that has one in its name ("One Mount").
            val counted = words.filter { it != "number" && it != "번" }
            if (counted.size == 1) NUMBERS.forEachIndexed { i, names -> if (counted[0] in names) return Pick(i) }
            if (words.any { it in OPTIONS } && words.all { it in OPTIONS || it in OPTION_FILLERS }) return Options
            val rest = words.filter { it !in FILLERS }
            if (rest.isNotEmpty() && rest.all { it in NO || it in YES } && rest.any { it in NO }) return Next
            if (rest.isNotEmpty() && rest.all { it in YES }) return Yes
            return Other(clean)
        }
    }
}
