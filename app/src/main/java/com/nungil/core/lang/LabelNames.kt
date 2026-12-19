package com.nungil.core.lang

import com.nungil.contract.Lang

/** Display names for the 80 COCO labels, in English, Korean (with its counter word) and Uzbek. */
object LabelNames {
    private class Ko(val name: String, val counter: String, val uz: String)

    private const val PEOPLE = "명"
    private const val ANIMALS = "마리"
    private const val MACHINES = "대"
    private const val BOOKS = "권"
    private const val THINGS = "개"

    private val table: Map<String, Ko> = linkedMapOf(
        "person" to Ko("사람", PEOPLE, "odam"),
        "bicycle" to Ko("자전거", MACHINES, "velosiped"),
        "car" to Ko("자동차", MACHINES, "mashina"),
        "motorcycle" to Ko("오토바이", MACHINES, "mototsikl"),
        "airplane" to Ko("비행기", MACHINES, "samolyot"),
        "bus" to Ko("버스", MACHINES, "avtobus"),
        "train" to Ko("기차", MACHINES, "poyezd"),
        "truck" to Ko("트럭", MACHINES, "yuk mashinasi"),
        "boat" to Ko("보트", MACHINES, "qayiq"),
        "traffic light" to Ko("신호등", THINGS, "svetofor"),
        "fire hydrant" to Ko("소화전", THINGS, "yong‘in gidranti"),
        "stop sign" to Ko("정지 표지판", THINGS, "to‘xtash belgisi"),
        "parking meter" to Ko("주차 요금기", THINGS, "parkomat"),
        "bench" to Ko("벤치", THINGS, "skameyka"),
        "bird" to Ko("새", ANIMALS, "qush"),
        "cat" to Ko("고양이", ANIMALS, "mushuk"),
        "dog" to Ko("개", ANIMALS, "it"),
        "horse" to Ko("말", ANIMALS, "ot"),
        "sheep" to Ko("양", ANIMALS, "qo‘y"),
        "cow" to Ko("소", ANIMALS, "sigir"),
        "elephant" to Ko("코끼리", ANIMALS, "fil"),
        "bear" to Ko("곰", ANIMALS, "ayiq"),
        "zebra" to Ko("얼룩말", ANIMALS, "zebra"),
        "giraffe" to Ko("기린", ANIMALS, "jirafa"),
        "backpack" to Ko("배낭", THINGS, "sumka"),
        "umbrella" to Ko("우산", THINGS, "soyabon"),
        "handbag" to Ko("핸드백", THINGS, "qo‘l sumkasi"),
        "tie" to Ko("넥타이", THINGS, "galstuk"),
        "suitcase" to Ko("여행 가방", THINGS, "chamadon"),
        "frisbee" to Ko("프리스비", THINGS, "frisbi"),
        "skis" to Ko("스키", THINGS, "chang‘i"),
        "snowboard" to Ko("스노보드", THINGS, "snoubord"),
        "sports ball" to Ko("공", THINGS, "to‘p"),
        "kite" to Ko("연", THINGS, "varrak"),
        "baseball bat" to Ko("야구 방망이", THINGS, "beysbol tayoqchasi"),
        "baseball glove" to Ko("야구 글러브", THINGS, "beysbol qo‘lqopi"),
        "skateboard" to Ko("스케이트보드", THINGS, "skeytbord"),
        "surfboard" to Ko("서핑보드", THINGS, "serfing taxtasi"),
        "tennis racket" to Ko("테니스 라켓", THINGS, "tennis raketkasi"),
        "bottle" to Ko("병", THINGS, "shisha idish"),
        "wine glass" to Ko("와인 잔", THINGS, "qadah"),
        "cup" to Ko("컵", THINGS, "piyola"),
        "fork" to Ko("포크", THINGS, "sanchqi"),
        "knife" to Ko("칼", THINGS, "pichoq"),
        "spoon" to Ko("숟가락", THINGS, "qoshiq"),
        "bowl" to Ko("그릇", THINGS, "kosa"),
        "banana" to Ko("바나나", THINGS, "banan"),
        "apple" to Ko("사과", THINGS, "olma"),
        "sandwich" to Ko("샌드위치", THINGS, "sendvich"),
        "orange" to Ko("오렌지", THINGS, "apelsin"),
        "broccoli" to Ko("브로콜리", THINGS, "brokkoli"),
        "carrot" to Ko("당근", THINGS, "sabzi"),
        "hot dog" to Ko("핫도그", THINGS, "hot-dog"),
        "pizza" to Ko("피자", THINGS, "pitsa"),
        "donut" to Ko("도넛", THINGS, "ponchik"),
        "cake" to Ko("케이크", THINGS, "tort"),
        "chair" to Ko("의자", THINGS, "stul"),
        "couch" to Ko("소파", THINGS, "divan"),
        "potted plant" to Ko("화분", THINGS, "tuvakdagi gul"),
        "bed" to Ko("침대", THINGS, "karavot"),
        "dining table" to Ko("탁자", THINGS, "stol"),
        "toilet" to Ko("변기", THINGS, "unitaz"),
        "tv" to Ko("텔레비전", MACHINES, "televizor"),
        "laptop" to Ko("노트북", MACHINES, "noutbuk"),
        "mouse" to Ko("마우스", THINGS, "sichqoncha"),
        "remote" to Ko("리모컨", THINGS, "pult"),
        "keyboard" to Ko("키보드", THINGS, "klaviatura"),
        "cell phone" to Ko("휴대폰", MACHINES, "telefon"),
        "microwave" to Ko("전자레인지", MACHINES, "mikroto‘lqinli pech"),
        "oven" to Ko("오븐", MACHINES, "duxovka"),
        "toaster" to Ko("토스터", MACHINES, "toster"),
        "sink" to Ko("싱크대", THINGS, "rakovina"),
        "refrigerator" to Ko("냉장고", MACHINES, "muzlatkich"),
        "book" to Ko("책", BOOKS, "kitob"),
        "clock" to Ko("시계", THINGS, "soat"),
        "vase" to Ko("꽃병", THINGS, "guldon"),
        "scissors" to Ko("가위", THINGS, "qaychi"),
        "teddy bear" to Ko("곰 인형", THINGS, "ayiqcha o‘yinchoq"),
        "hair drier" to Ko("헤어드라이어", THINGS, "fen"),
        "toothbrush" to Ko("칫솔", THINGS, "tish cho‘tkasi"),
    )

    private val byUzbek: Map<String, String> = table.entries.associate { (label, names) -> bare(names.uz) to label }

    private fun bare(text: String) = text.lowercase().filter { it !in "'‘’ʻʼ`" }.replace('-', ' ')

    /** COCO label for an exact Uzbek display name, with or without its apostrophes ("to‘p", "top"), or null. */
    fun labelForUzbek(name: String): String? = byUzbek[bare(name.trim())]

    private val byKorean: Map<String, String> = table.entries.associate { (label, ko) -> ko.name to label }

    /** The 80 COCO labels, in model order. */
    val labels: List<String> = table.keys.toList()

    fun isKnown(label: String): Boolean = label in table

    /** Name to speak or show. Unknown labels (for example a saved name) are returned unchanged. */
    fun name(label: String, lang: Lang): String =
        when (lang) {
            Lang.EN -> null
            Lang.KO -> table[label]?.name
            Lang.UZ -> table[label]?.uz
        } ?: label

    /** Korean counter word: 명 for people, 마리 for animals, 대 for machines, 권 for books, else 개. */
    fun counterKo(label: String): String = table[label]?.counter ?: THINGS

    /** COCO label for an exact Korean display name ("의자" gives "chair"), or null. */
    fun labelForKorean(name: String): String? = byKorean[name.trim()]
}
