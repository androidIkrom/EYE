package com.nungil.core.ui

import com.nungil.contract.Lang
import java.util.Locale

/**
 * Spoken help. One entry per navigation destination (keyed by its id name, e.g. "search_camera") plus
 * general topics, in English, Korean and Uzbek. "help" speaks the current screen; "what is walk mode" a topic.
 */
object ScreenHelp {
    private class Text(val en: String, val ko: String, val uz: String)

    private val screens: Map<String, Text> = mapOf(
        "home" to Text(
            "Home. Look around, find something, or open what you saved. The button at the bottom turns voice commands on.",
            "홈 화면이에요. 주변 둘러보기, 물건 찾기, 저장한 것을 열 수 있어요. 맨 아래 버튼으로 음성 명령을 켤 수 있어요.",
            "Bosh sahifa. Atrofga qarang, biror narsani toping yoki saqlanganlarni oching. Pastdagi tugma ovozli buyruqlarni yoqadi.",
        ),
        "onboarding" to Text(
            "Welcome. Listen to the introduction, then press start at the bottom.",
            "시작 화면이에요. 소개를 듣고 아래의 시작하기를 눌러 주세요.",
            "Xush kelibsiz. Tanishtiruvni tinglang, keyin pastdagi boshlash tugmasini bosing.",
        ),
        "scan_hub" to Text(
            "Scan menu. Choose look around, live scan, walk mode or history.",
            "둘러보기 메뉴예요. 주변 둘러보기, 실시간 안내, 걷기 모드, 기록 중에서 골라 주세요.",
            "Skaner menyusi. Atrofga qarash, jonli skaner, yurish rejimi yoki tarixni tanlang.",
        ),
        "settings" to Text(
            "Settings. Choose the camera, the model, how sure I must be, the language and high contrast.",
            "설정 화면이에요. 카메라, 모델, 확신도, 언어, 고대비 화면을 바꿀 수 있어요.",
            "Sozlamalar. Kamera, model, ishonch darajasi, til va yuqori kontrastni tanlang.",
        ),
        "devices" to Text(
            "Glasses and headphones. The first button connects headphones by Bluetooth. Find the glasses looks for their camera on your Wi-Fi. You can also say connect the glasses, or use the phone camera.",
            "안경과 이어폰 화면이에요. 첫 번째 버튼은 블루투스 이어폰을 연결해요. 안경 찾기는 같은 와이파이에서 안경 카메라를 찾아요. 안경 연결, 휴대폰 카메라 라고 말해도 돼요.",
            "Ko‘zoynak va quloqchin. Birinchi tugma quloqchinni Bluetooth orqali ulaydi. Ko‘zoynakni topish tugmasi uning kamerasini Wi-Fi tarmog‘ingizdan qidiradi. Ko‘zoynakni ula yoki telefon kamerasi desangiz ham bo‘ladi.",
        ),
        "history" to Text(
            "History. Tap a scan to hear it again. Touch and hold to delete it.",
            "기록 화면이에요. 누르면 다시 들려드리고, 길게 누르면 지울 수 있어요.",
            "Tarix. Qayta eshitish uchun yozuvni bosing. O‘chirish uchun bosib turing.",
        ),
        "scan" to Text(
            "Look around. Hold the phone upright and turn slowly in a full circle. I will tell you what is around you.",
            "주변 둘러보기 화면이에요. 휴대폰을 세우고 천천히 한 바퀴 돌면 주변을 알려드려요.",
            "Atrofga qarash. Telefonni tik ushlang va sekin to‘liq aylaning. Atrofingizda nima borligini aytaman.",
        ),
        "walk" to Text(
            "Walk mode. Hold the phone at chest height with the camera forward. I warn about walls, steps, stairs and people. " +
                "Say save this place as home to remember a place, and take me home to be guided there. Say stop to pause.",
            "걷기 모드예요. 휴대폰을 가슴 높이에서 앞을 보게 들어 주세요. 벽, 턱, 계단, 사람을 알려 드려요. " +
                "여기를 집으로 저장해 줘라고 하면 장소를 기억하고, 집까지 안내해 줘라고 하면 안내해 드려요. 멈추려면 멈춰라고 말해 주세요.",
            "Yurish rejimi. Telefonni ko‘krak balandligida, kamerasini oldinga qaratib ushlang. Devor, pog‘ona, zina va odamlar haqida ogohlantiraman. " + "Joyni eslab qolish uchun buni uy deb saqla deng, yo‘l ko‘rsatishim uchun meni uyga olib bor deng. To‘xtatish uchun to‘xta deng.",
        ),
        // Walk mode while it is used to go somewhere; not a destination of its own.
        "go" to Text(
            "Go somewhere. Say or type a place, or press a button for home, the nearest bus stop, metro, pharmacy, clinic or hospital. " +
                "On the way I say every turn. One long vibration is left, two are right, and a short one means the phone points along the way. " +
                "Ask how far, which way, read the whole route, or where am I. Say stop navigation to end.",
            "길 안내 화면이에요. 장소를 말하거나 입력하세요. 집, 가까운 버스 정류장, 지하철역, 약국, 의원, 병원 버튼도 있어요. " +
                "가는 동안 갈림길마다 알려 드려요. 긴 진동 한 번은 왼쪽, 두 번은 오른쪽, 짧은 진동은 휴대폰이 갈 방향을 향했다는 뜻이에요. " +
                "얼마나 남았어, 어느 쪽, 전체 경로, 여기 어디야 라고 물어보세요. 끝내려면 안내 중지라고 말해 주세요.",
            "Navigatsiya. Joyni ayting yoki yozing, yoki uy, eng yaqin bekat, metro, dorixona, poliklinika va shifoxona tugmalaridan birini bosing. " +
                "Yo‘lda har bir burilishni aytaman. Bitta uzun titrash chapga, ikkitasi o‘ngga, qisqa titrash esa telefon yo‘l tomonga qaraganini bildiradi. " +
                "Qancha qoldi, qaysi tomonga, butun yo‘lni ayt yoki men qayerdaman deb so‘rang. Tugatish uchun navigatsiyani to‘xtat deng.",
        ),
        "search" to Text(
            "Find. Say or type what to look for, for example my bag.",
            "찾기 화면이에요. 찾을 것을 말하거나 입력해 주세요. 예를 들어 가방이라고 말해 보세요.",
            "Topish. Nimani qidirishni ayting yoki yozing, masalan: sumkam.",
        ),
        "search_camera" to Text(
            "Finding. Move the phone slowly. The beeps get faster as you point at it, and the phone vibrates when it is straight ahead.",
            "찾는 중이에요. 휴대폰을 천천히 움직여 주세요. 가까워질수록 소리가 빨라지고, 정면에 오면 진동이 울려요.",
            "Qidiruv. Telefonni sekin harakatlantiring. Narsaga yaqin qaratganingiz sari signal tezlashadi, u to‘g‘ri oldinda bo‘lganda telefon titraydi.",
        ),
        "saved" to Text(
            "Saved. People, cars and objects you taught me. Add new ones with the button at the bottom.",
            "저장한 것 화면이에요. 알려주신 사람, 자동차, 물건이 있어요. 아래 버튼으로 새로 추가할 수 있어요.",
            "Saqlanganlar. Siz o‘rgatgan odamlar, mashinalar va narsalar. Yangisini pastdagi tugma bilan qo‘shing.",
        ),
        "person" to Text(
            "A saved person. You can rename or delete them.",
            "저장한 사람이에요. 이름을 바꾸거나 지울 수 있어요.",
            "Saqlangan odam. Ismini o‘zgartirish yoki o‘chirish mumkin.",
        ),
        "add_person" to Text(
            "Add a person. Say or type their name, then continue.",
            "사람 추가 화면이에요. 이름을 말하거나 입력한 뒤 다음을 눌러 주세요.",
            "Odam qo‘shish. Ismini ayting yoki yozing, keyin davom eting.",
        ),
        "enroll" to Text(
            "Learn a face. Point the camera at the face and follow the spoken steps: straight, left, right, up and down.",
            "얼굴 등록 화면이에요. 카메라를 얼굴에 맞추고 안내에 따라 정면, 왼쪽, 오른쪽, 위, 아래를 보여 주세요.",
            "Yuzni o‘rganish. Kamerani yuzga qarating va aytilgan qadamlarni bajaring: to‘g‘ri, chapga, o‘ngga, tepaga va pastga.",
        ),
        "item" to Text(
            "A saved item. You can rename or delete it.",
            "저장한 물건이에요. 이름을 바꾸거나 지울 수 있어요.",
            "Saqlangan narsa. Nomini o‘zgartirish yoki o‘chirish mumkin.",
        ),
        "add_item" to Text(
            "Add an item. Say or type its name, then continue.",
            "물건 추가 화면이에요. 이름을 말하거나 입력한 뒤 다음을 눌러 주세요.",
            "Narsa qo‘shish. Nomini ayting yoki yozing, keyin davom eting.",
        ),
        "item_enroll" to Text(
            "Learn an item. Hold the item in front of the camera, keep still, then move it left and right.",
            "물건 등록 화면이에요. 물건을 카메라 앞에 두고 가만히 있다가 왼쪽과 오른쪽으로 움직여 주세요.",
            "Narsani o‘rganish. Narsani kamera oldida qimirlatmay ushlang, keyin chapga va o‘ngga siljiting.",
        ),
        "reader" to Text(
            "Read text. Point the camera at printed text or a QR code and I will read it. Say which bus is this to hear a bus number.",
            "글자 읽기 화면이에요. 카메라를 글자나 QR 코드에 맞추면 읽어 드려요. 버스 번호는 몇 번 버스야 라고 물어보세요.",
            "Matn o‘qish. Kamerani bosma matn yoki QR kodga qarating, o‘qib beraman. Avtobus raqamini bilish uchun bu qaysi avtobus deng.",
        ),
    )

    private val topics: Map<String, Text> = mapOf(
        "voice" to Text(
            "Voice commands: press the microphone button on Home, then just speak. Say stop listening to turn it off.",
            "음성 명령: 홈의 마이크 버튼을 누르고 말씀하세요. 끄려면 듣기 중지라고 말해 주세요.",
            "Ovozli buyruqlar: bosh sahifadagi mikrofon tugmasini bosing va gapiring. O‘chirish uchun mikrofonni o‘chir deng.",
        ),
        "language" to Text(
            "Say Korean or English to switch the language, or change it in Settings.",
            "한국어나 영어라고 말하면 언어가 바뀌어요. 설정에서도 바꿀 수 있어요.",
            "Tilni almashtirish uchun o‘zbekcha, inglizcha yoki koreyscha deng, yoki uni sozlamalarda o‘zgartiring.",
        ),
        "learner" to Text(
            "Learner mode explains each screen when it opens.",
            "학습 모드는 화면이 열릴 때마다 설명해 드려요.",
            "O‘rganish rejimi har bir ekranni ochilganda tushuntiradi.",
        ),
        "contrast" to Text(
            "High contrast shows white and yellow on black. Turn it on in Settings.",
            "고대비 화면은 검은 바탕에 흰색과 노란색으로 보여 줘요. 설정에서 켤 수 있어요.",
            "Yuqori kontrast qora fonda oq va sariq rangni ko‘rsatadi. Uni sozlamalarda yoqing.",
        ),
        "faces" to Text(
            "Save a person's face under Saved, then I say their name when I see them.",
            "저장한 것에서 사람 얼굴을 등록하면, 보일 때 이름을 말해 드려요.",
            "Odam yuzini saqlanganlar bo‘limida saqlang, uni ko‘rganimda ismini aytaman.",
        ),
        "coverage" to Text(
            "The ring shows how much of the room you have turned through. The scan ends when it is full.",
            "원은 방을 얼마나 돌았는지 보여 줘요. 원이 다 차면 둘러보기가 끝나요.",
            "Halqa xonaning qancha qismini aylanib ko‘rganingizni ko‘rsatadi. U to‘lganda skanerlash tugaydi.",
        ),
        "bus" to Text(
            "Say last bus 12, or how often is bus 12, for the Tashkent timetable. At a stop say which bus is this, and say nearest bus stop to walk to one.",
            "12번 버스 막차, 12번 버스 얼마나 자주 와 라고 물어보세요. 정류장에서는 몇 번 버스야, 정류장을 찾을 때는 가까운 버스 정류장이라고 말해 주세요.",
            "Toshkent jadvali uchun o‘n ikkinchi avtobus qachongacha yuradi yoki o‘n ikkinchi avtobus necha daqiqada keladi deb so‘rang. Bekatda bu qaysi avtobus deng, bekatga borish uchun eng yaqin bekat deng.",
        ),
        "live" to Text(
            "Live scan tells you about things as soon as the camera finds them.",
            "실시간 안내는 카메라가 찾는 즉시 알려드려요.",
            "Jonli skaner kamera topgan narsalarni darhol aytib turadi.",
        ),
    )

    /** Spoken words to topic keys; longer phrases are checked first. Keys may also be screen names. */
    private val words: List<Pair<String, String>> = listOf(
        "bus" to "bus", "버스" to "bus",
        "qurilma" to "devices", "kozoynak" to "devices", "quloqchin" to "devices", "bluetooth" to "devices", "headphones" to "devices",
        "glasses" to "devices", "devices" to "devices", "안경" to "devices", "이어폰" to "devices", "블루투스" to "devices",
        "navigatsiya" to "go", "yol korsat" to "go", "navigation" to "go", "directions" to "go", "go somewhere" to "go", "길 안내" to "go", "길안내" to "go",
        // Uzbek, without apostrophes ([topicOf]).
        "jonli skaner" to "live", "jonli" to "live", "yurish" to "walk", "atrofga qara" to "scan", "skaner" to "scan",
        "qidir" to "search", "topish" to "search", "saqlangan" to "saved", "tarix" to "history", "sozlama" to "settings",
        "ovoz" to "voice", "mikrofon" to "voice", "organish" to "learner", "kontrast" to "contrast", "matn" to "reader",
        "oqish" to "reader", "yuz" to "faces", "halqa" to "coverage", "foiz" to "coverage", "til" to "language",
        "live scan" to "live", "live" to "live", "실시간" to "live",
        "walk mode" to "walk", "walk" to "walk", "걷기" to "walk", "보행" to "walk",
        "full scan" to "scan", "look around" to "scan", "scan" to "scan", "둘러보기" to "scan", "스캔" to "scan",
        "search" to "search", "find" to "search", "찾기" to "search", "검색" to "search",
        "saved" to "saved", "저장" to "saved",
        "history" to "history", "기록" to "history",
        "settings" to "settings", "설정" to "settings",
        "voice" to "voice", "microphone" to "voice", "음성" to "voice", "마이크" to "voice",
        "language" to "language", "언어" to "language",
        "learner" to "learner", "학습" to "learner",
        "contrast" to "contrast", "고대비" to "contrast",
        "read" to "reader", "글자" to "reader", "qr" to "reader",
        "face" to "faces", "얼굴" to "faces",
        "ring" to "coverage", "coverage" to "coverage", "percent" to "coverage", "퍼센트" to "coverage",
    ).sortedByDescending { it.first.length }

    fun hasScreen(screen: String): Boolean = screen in screens

    fun forScreen(screen: String, lang: Lang): String =
        screens[screen]?.pick(lang) ?: ShellPhrases.text(Phrase.HELP_GENERAL, lang)

    /** Help for a spoken topic ("walk mode", "검색"), or null when the topic is unknown. */
    fun forTopic(topic: String, lang: Lang): String? {
        val key = topicOf(topic) ?: return null
        return (topics[key] ?: screens[key])?.pick(lang)
    }

    fun topicOf(text: String): String? {
        val t = text.lowercase(Locale.ROOT).filter { it !in "'‘’ʻʼ`" }
        return words.firstOrNull { t.contains(it.first) }?.second
    }

    private fun Text.pick(lang: Lang) = lang.pick(en, ko, uz)
}

/** The twenty-second introduction spoken on first launch. */
object OnboardingText {
    fun intro(lang: Lang): String = if (lang == Lang.UZ) {
        "Salom, mening ismim Eye. Atrofingizda nima borligini faqat shu telefon yordamida, internetsiz ham aytib beraman. " +
            "Meni uyg‘otish uchun Eye deng, keyin nima kerakligini ayting. Tugatgach Eye to‘xta deng. " +
            "Atrofga qara deng yoki bosh sahifadagi birinchi kartani bosing, keyin sekin to‘liq aylaning. " +
            "Biror narsani topish uchun sumkamni top deng va signalga ergashing. " +
            "Avtobus bekatiga borish uchun eng yaqin bekat deng. " +
            "Menga odamlar va narsalarni o‘rgatish uchun saqlanganlar deng. " +
            "Boshlash uchun pastdagi boshlash tugmasini bosing."
    } else if (lang == Lang.KO) {
        "안녕하세요, 눈길이에요. 인터넷 없이 이 휴대폰만으로 주변에 무엇이 있는지 알려드려요. " +
            "저를 부를 때는 눈길아 라고 말해 주세요. 그만하려면 눈길아 그만 이라고 말해 주세요. " +
            "주변 둘러보기라고 말하거나 홈의 첫 번째 카드를 누른 뒤 천천히 한 바퀴 돌아 보세요. " +
            "가방 찾아줘처럼 말하면 소리를 따라 찾을 수 있어요. " +
            "저장한 것이라고 말하면 사람과 물건을 알려 줄 수 있어요. " +
            "아래의 시작하기를 눌러 시작해 주세요."
    } else {
        "Hello, I am Eye. I tell you what is around you, using only this phone, even without internet. " +
            "Say Eye to wake me, then say what you need. Say Eye stop when you are done. " +
            "Say look around, or tap the first card on the home screen, then turn slowly in a circle. " +
            "Say find and a thing, like find my bag, and follow the beeps. " +
            "Say saved to teach me people and things. " +
            "Press start at the bottom to begin."
    }
}
