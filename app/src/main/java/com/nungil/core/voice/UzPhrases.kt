package com.nungil.core.voice

/**
 * Whole Uzbek phrases and the English command each one means, spelled as the recognizer's dictionary spells them
 * ("to'xta"): UzCommands compares them, and the recognizer listens for them (UzGrammar). The polite forms ("qarang",
 * "qarachi", "ochib bering") are not listed: UzCommands takes them back to the plain one.
 */
internal object UzPhrases {
    /** A stop said several times stays that many stops, so these are apart from [ALL]. */
    val STOP = listOf("to'xta", "to'xtab", "to'xtat", "to'xtang", "to'xtating", "bas", "bo'ldi", "yetar", "yetadi", "jim", "jim bo'l", "stop")

    val ALL: Map<String, String> = buildMap {
        fun of(english: String, vararg uzbek: String) = uzbek.forEach { put(it, english) }
        // Answers.
        of(
            "yes", "ha", "ha ha", "albatta", "mayli", "xo'p", "xo'p bo'ladi", "bo'ladi", "to'g'ri", "ketdik", "ha shu", "shu", "ha kerak",
            "kerak", "ha boshla", "xo'sh", "ha albatta", "ha to'g'ri", "ha mayli", "ha bo'ladi", "roziman", "ha xohlayman", "xohlayman",
            "aynan", "xuddi shu", "ha xuddi shu",
        )
        of(
            "no", "yo'q", "yo'q yo'q", "kerak emas", "kerakmas", "yo'q kerak emas", "yo'q rahmat", "noto'g'ri", "bu emas", "yo'q bu emas",
            "shu emas", "xohlamayman", "yo'q xohlamayman", "hozir emas", "keyinroq", "rahmat kerak emas", "unday emas",
        )
        of("next", "keyingisi", "keyingi", "boshqasi", "boshqa", "boshqa joy", "keyingi joy", "boshqasini ayt", "keyingisini ayt", "yana boshqasi")
        of("the first one", "birinchisi", "birinchi", "bir", "bir raqam", "birinchisini tanla", "birinchisiga")
        of("the second one", "ikkinchisi", "ikkinchi", "ikki", "ikki raqam", "ikkinchisini tanla", "ikkinchisiga")
        of("the third one", "uchinchisi", "uchinchi", "uch", "uch raqam", "uchinchisini tanla", "uchinchisiga")
        of("options", "variantlar", "ro'yxat", "hammasini ayt", "qanday variantlar bor", "variantlarni ayt", "ro'yxatni ayt", "ro'yxatni o'qi")
        of("replace", "almashtir", "almashtirish", "o'rnini almashtir", "qayta o'rgan", "qaytadan o'rgan", "yangisiga almashtir")
        of("skip", "o'tkazib yubor", "o'tkaz", "o'qima", "keyingisiga o't")
        of("another text", "boshqa matn", "boshqa yozuv", "boshqa matnni o'qi", "boshqa yozuvni o'qi", "keyingi matn")
        // Going.
        of(
            "how far", "qancha qoldi", "yana qancha qoldi", "qancha yo'l qoldi", "necha metr qoldi", "necha daqiqa qoldi", "necha minut qoldi",
            "qachon yetib boraman", "qachon yetamiz", "qachon yetib boramiz", "uzoqmi", "masofa", "qancha vaqt qoldi", "ko'p qoldimi",
            "yana ko'p qoldimi", "manzilgacha qancha", "necha qadam qoldi", "qancha masofa qoldi", "yetib keldikmi", "keldikmi",
        )
        of(
            "what's next", "keyin nima", "keyingi burilish", "keyin qayerga", "keyingi qadam", "endi nima", "keyin nima qilaman",
            "endi nima qilay", "qayerda burilaman", "qachon burilaman",
        )
        of(
            "which way", "qayerga yuray", "qaysi tomonga", "qaysi tomonga yuray", "qayoqqa yuray", "qayerga yurish kerak", "yo'nalish", "qayoqqa",
            "qaysi tarafga", "qaysi tarafga yuray", "qaysi tomonga boray", "qayoqqa boray", "qayerga boray", "qayerga boraman", "qayerga burilay", "qaysi tomonga burilay",
            "yo'nalishni ayt", "endi qayerga",
        )
        of(
            "where am i", "men qayerdaman", "qayerdaman", "bu qaysi ko'cha", "qaysi ko'chadaman", "joylashuvim", "hozir qayerdaman",
            "men hozir qayerdaman", "qayerda turibman", "men qayerda turibman", "bu qayer", "bu qanaqa joy", "bu qaysi joy", "biz qayerdamiz",
            "ko'cha nomi", "manzilim", "joylashuvimni ayt", "qattaman", "men qattaman",
        )
        of(
            "read the whole route", "butun yo'l", "butun yo'lni ayt", "yo'lni ayt", "yo'lni aytib ber", "yo'lni tushuntir", "burilishlarni ayt",
            "nechta burilish bor", "yo'l qanday", "hamma burilishlar", "hamma burilishlarni ayt",
        )
        of("quiet updates", "xabarlarni o'chir", "kamroq gapir", "xabarlar kerak emas", "kam gapir", "ko'p gapirma")
        of("updates on", "xabarlarni yoq", "ko'proq gapir", "xabarlarni qayta yoq")
        of(
            "go mode", "navigatsiya", "yo'l ko'rsat", "yo'l ko'rsatish", "qayerga boramiz", "biror joyga bor", "bir joyga bor", "joy qidir",
            "yo'l top", "manzil qidir", "manzilni qidir", "yo'lni ko'rsat", "navigatsiyani och", "navigatsiyani boshla", "yo'l boshla",
            "biror joyga olib bor",
        )
        of(
            "save this place", "shu joyni saqla", "bu joyni saqla", "joyni saqla", "buni saqla", "shu yerni saqla", "bu yerni saqla",
            "turgan joyimni saqla", "joylashuvni saqla", "manzilni saqla", "shu joyni eslab qol", "bu joyni eslab qol",
        )
        of("save this place as uy", "uyimni saqla", "uyni saqla", "bu mening uyim", "shu yer uyim", "bu yer mening uyim")
        of("go to uy", "uyga", "uyimga", "uyga qaytamiz", "uyga qaytaylik", "uyga ketdik", "uyga ketamiz", "uyga qaytish", "uyga yo'l ko'rsat", "uyimga yo'l ko'rsat")
        // The nearest place, as it is asked without "nearest".
        of("eng yaqin avtobus bekati", "avtobus bekati", "bekat qayerda", "bekatni top", "avtobus bekati qayerda", "ostanovka", "ostanovka qayerda", "eng yaqin ostanovka")
        of("eng yaqin metro bekati", "metro qayerda", "metro bekati", "metroni top", "metro bekati qayerda")
        of("eng yaqin dorixona", "dorixona qayerda", "dorixonani top", "apteka qayerda", "aptekani top")
        of("eng yaqin shifoxona", "shifoxona qayerda", "shifoxonani top", "kasalxona qayerda", "kasalxonani top")
        of("eng yaqin poliklinika", "poliklinika qayerda", "poliklinikani top")
        // The time, the date, the weather.
        of(
            "what time is it", "soat necha", "soat nechi", "soat nechchi", "hozir soat necha", "soat necha bo'ldi", "vaqt necha", "soatni ayt", "vaqt",
            "soat nechchi bo'ldi", "hozir soat nechchi", "hozir soat nechi", "soat nechi bo'ldi", "vaqtni ayt", "vaqt qancha", "vaqt qancha bo'ldi",
            "soat qancha", "soat qancha bo'ldi", "hozir vaqt qancha",
        )
        of(
            "what is the date", "bugun qaysi kun", "bugun nima kun", "qaysi kun", "bugun nechanchi", "bugun sana nechchi", "sana", "bugungi sana",
            "bugun qanaqa kun", "bugun nechanchi sana", "bugun nechanchi chislo", "sanani ayt", "bugungi sanani ayt", "bugun haftaning qaysi kuni",
            "hafta kuni", "bugun sana qanday",
        )
        of(
            "weather", "ob havo", "ob havo qanday", "havo qanday", "bugun havo qanday", "ob havoni ayt", "ob havo ma'lumoti", "harorat",
            "yomg'ir yog'adimi", "bugun yomg'ir yog'adimi", "havo sovuqmi", "havo issiqmi", "tashqarida havo qanday", "bugun ob havo qanday",
            "necha daraja", "hozir necha daraja", "havo harorati", "pogoda", "pogoda qanday", "soyabon kerakmi",
        )
        // Screens.
        of(
            "look around", "atrofga qara", "atrofiga qara", "atrofimga qara", "atrofga", "atrofni skanerla", "atrofni ko'rsat", "atrofda nima bor",
            "atrofimda nima bor", "to'liq skaner", "skaner", "skanerla", "skan", "atrofni ayt", "atrofga qarash", "atrofni tekshir",
            "atrofimni tekshir", "atrofimda nimalar bor", "atrofda nimalar bor", "atrofimni ayt", "xonada nima bor", "xonani skanerla",
            "yonimda nima bor", "yon atrofga qara", "atrofni tasvirla", "skaner qil", "skanerni boshla",
        )
        of(
            "live scan", "jonli skaner", "jonli", "jonli skan", "jonli ko'rsat", "jonli rejim", "jonli skanerni och", "jonli skanerni boshla",
            "jonli skanerni yoq", "doimiy skaner", "ko'rganingni ayt", "ko'rganingni aytib tur",
        )
        of(
            "walk mode", "yurish rejimi", "yurish", "yuramiz", "piyoda", "piyoda rejimi", "yurish rejimini och", "to'siqlar", "yurish rejimini yoq",
            "yurishni boshla", "yurish rejimini boshla", "ko'chaga chiqamiz", "to'siqlarni ayt", "to'siq bormi", "oldimda to'siq bormi",
            "yo'lda nima bor", "sayr qilamiz",
        )
        of("scan menu", "skaner menyusi", "skaner turlari")
        of(
            "saved", "saqlanganlar", "saqlanganlarni och", "saqlangan", "ro'yxatim", "mening ro'yxatim", "saqlanganlarni ko'rsat",
            "saqlanganlar ro'yxati", "nimalar saqlangan",
        )
        of("saved people", "saqlangan odamlar", "odamlar", "odamlarni ko'rsat", "tanishlar", "tanishlarim", "saqlangan tanishlar")
        of("saved objects", "saqlangan narsalar", "narsalar", "narsalarim", "buyumlar", "buyumlarim", "narsalarni ko'rsat", "saqlangan buyumlar")
        of("saved cars", "saqlangan mashinalar", "mashinalar", "mashinalarim")
        of(
            "settings", "sozlamalar", "sozlamalarni och", "sozlama", "sozlash", "sozlamalarga o't", "sozlamalarga kir", "sozlamani och",
            "nastroyka", "nastroykalar",
        )
        of("history", "tarix", "tarixni och", "tarixni ko'rsat", "oxirgi skanerlar", "oldingi skanerlar", "oxirgi natijalar", "tarixni ayt")
        // Not "home": on "Where to?" that is the user's own home.
        of(
            "home screen", "bosh sahifa", "bosh sahifaga", "bosh ekran", "bosh menyu", "asosiy ekran", "asosiy sahifa", "menyu", "bosh sahifaga o't",
            "bosh sahifaga qayt", "bosh sahifani och", "bosh ekranga qayt", "asosiy menyu", "menyuni och",
        )
        of(
            "read text", "matnni o'qi", "matn o'qi", "yozuvni o'qi", "matn", "o'qish", "matn o'qish", "kodni o'qi", "yozuvlarni o'qi", "bu yerda nima yozilgan",
            "nima yozilgan", "nima deb yozilgan", "bu yerda nima deb yozilgan", "unda nima yozilgan", "xatni o'qi", "qog'ozni o'qi", "kitobni o'qi",
            "narxini o'qi", "narxi qancha", "shtrix kodni o'qi", "matnni ko'rish", "yozuv",
        )
        of("read", "o'qi", "o'qing", "ha o'qi", "o'qib", "eshittir", "boshidan o'qi", "ovoz chiqarib o'qi")
        of("find", "top", "topish", "qidir", "qidirish", "qidiruv", "biror narsani top", "narsa top", "biror narsa top", "narsani topish", "narsa qidir", "izla")
        // Glasses and headphones. "Ko'zoynakni top" stays a search, and "ko'zoynakni o'chir" deletes a saved thing.
        of("devices", "qurilmalar", "qurilmalarni och", "qurilmalarni ko'rsat", "qurilma ulash")
        of(
            "connect glasses", "ko'zoynakni ula", "ko'zoynakka ulan", "ko'zoynakni yoq", "ko'zoynakni ishlat", "ko'zoynak kamerasi",
            "ko'zoynak kamerasini yoq", "ko'zoynak kamerasiga o't", "ko'zoynakdan qara", "aqlli ko'zoynakni ula",
        )
        of(
            "disconnect glasses", "ko'zoynakni uz", "ko'zoynak kamerasini o'chir", "telefon kamerasi", "telefon kamerasini yoq",
            "telefon kamerasiga o't", "telefon kamerasidan qara",
        )
        of("glasses status", "ko'zoynak ulanganmi", "ko'zoynak ulandimi", "ko'zoynak ishlayaptimi", "ko'zoynakni tekshir")
        of(
            "connect headphones", "quloqchinni ula", "quloqchinga ulan", "naushnikni ula", "blutuz", "blutuzni yoq", "blutuzni och",
            "blutuz orqali ula", "quloqchin ulash",
        )
        of("headphones status", "quloqchin ulanganmi", "quloqchin ulandimi", "quloqchin ishlayaptimi", "quloqchinni tekshir")
        of("headphones microphone", "quloqchin mikrofoni", "quloqchin mikrofonini yoq", "quloqchindan eshit")
        of("phone microphone", "telefon mikrofoni", "telefon mikrofonini yoq", "telefondan eshit")
        // Questions.
        of(
            "who is this", "bu kim", "kim bu", "oldimda kim bor", "oldimda kim", "u kim", "bu odam kim", "bu kim bo'ldi", "kim turibdi", "oldimda kim turibdi",
            "kim keldi", "yonimda kim bor", "bu kishi kim", "bu yerda kim bor", "kim bor", "bu kimligini ayt",
        )
        of(
            "what is this", "bu nima", "nima bu", "oldimda nima bor", "oldimda nima", "nima ko'ryapsan", "qo'limda nima bor", "qo'limdagi nima",
            "bu narsa nima", "bu nimaligini ayt", "nimani ko'ryapsan", "nima ko'rinyapti", "qo'limdagi narsa nima", "oldimda nima turibdi",
            "bu nima o'zi", "bu qanaqa narsa", "nimani ushlab turibman",
        )
        of(
            "help", "yordam", "nima deyish mumkin", "nima qila olasan", "nima deyin", "buyruqlar", "qanday ishlatiladi", "bu qaysi ekran",
            "yordam kerak", "yordam ber", "nima qilsam bo'ladi", "nimalar qila olasan", "qanday buyruqlar bor", "buyruqlarni ayt", "nima deyishim mumkin",
            "bu yerda nima qilaman", "tushuntir", "tushuntirib ber", "qanday foydalanaman", "menga yordam ber", "qaysi ekrandaman",
        )
        of(
            "which bus is this", "bu qaysi avtobus", "qaysi avtobus", "qaysi avtobus keldi", "qaysi avtobus kelyapti", "avtobus raqami",
            "avtobus raqamini o'qi", "avtobus raqamini ayt", "bu nechanchi avtobus", "nechanchi avtobus", "nechanchi avtobus keldi",
            "nechanchi avtobus kelyapti", "qaysi avtobus kelayapti", "avtobusning raqami nechchi", "avtobus keldimi",
        )
        // Doing.
        of("start", "boshla", "boshlash", "davom et", "davom ettir", "boshlang", "davom", "boshlaymiz", "boshladik", "qani boshladik", "davom etamiz", "ishga tushir")
        of(
            "repeat", "takrorla", "qayta ayt", "yana ayt", "nima deding", "qaytar", "eshitmadim", "yana bir marta", "takrorlang", "qaytadan ayt",
            "boshqatdan ayt", "yana bir marta ayt", "yana bir bor ayt", "nima dedingiz", "qaytarib ayt", "bir marta yana ayt", "yaxshi eshitmadim", "takrorlab yubor",
        )
        of("back", "orqaga", "orqaga qayt", "qayt", "ortga", "ortga qayt", "chiqish", "chiq", "yop", "orqaga qaytish", "yopish", "ekranni yop", "bu yerdan chiq", "oldingi sahifa")
        of("delete", "o'chir", "o'chirib tashla", "o'chirish", "olib tashla", "ha o'chir", "yana o'chir", "buni o'chir", "o'chirib yubor", "yo'q qil")
        of("pause", "to'xtatib tur", "pauza", "biroz to'xta", "bir oz to'xta", "kutib tur", "to'xtab tur", "shoshma")
        of("switch camera", "kamerani almashtir", "kamerani o'zgartir", "boshqa kamera", "kamera", "kamerani almashtirish", "kamerani aylantir")
        of("front camera", "old kamera", "oldi kamera", "oldingi kamera", "selfi", "ol kamera", "ov kamera", "old kamerani yoq", "oldingi kamerani yoq", "old kameraga o't")
        of("back camera", "orqa kamera", "orqadagi kamera", "orqa kamerani yoq", "orqadagi kamerani yoq", "orqa kameraga o't")
        of(
            "stop navigation", "yo'lni to'xtat", "navigatsiyani to'xtat", "navigatsiyani to'xta", "yo'l ko'rsatishni to'xtat", "borishni bekor qil", "bekor qil",
            "navigatsiyani o'chir", "bormayman", "endi bormayman", "yo'lni bekor qil",
        )
        of(
            "stop listening", "mikrofonni o'chir", "tinglama", "tinglashni to'xtat", "ovozli buyruqlarni o'chir", "ovozni o'chir", "eshitma",
            "mikrofonni yop", "boshqa eshitma", "quloq solma",
        )
        // Settings.
        of("uzbek", "o'zbekcha", "o'zbek tili", "o'zbek tilida gapir", "o'zbekcha gapir", "til o'zbekcha", "o'zbek tiliga o't")
        of("english", "inglizcha", "ingliz tili", "ingliz tilida gapir", "inglizcha gapir", "til inglizcha", "ingliz tiliga o't")
        of("korean", "koreyscha", "koreys tili", "koreyscha gapir", "koreys tilida gapir", "koreys tiliga o't")
        of("learner mode on", "o'rganish rejimi", "o'rganish rejimini yoq", "o'rgatish rejimi", "o'rgatish rejimini yoq")
        of("learner mode off", "o'rganish rejimini o'chir", "o'rgatish rejimini o'chir")
        of("clock directions on", "soat yo'nalishi", "soat yo'nalishini yoq", "yo'nalishni soatda ayt", "soat bo'yicha ayt")
        of("clock directions off", "soat yo'nalishini o'chir", "yo'nalishni so'z bilan ayt", "so'z bilan ayt")
        of("high contrast on", "yuqori kontrast", "yuqori kontrastni yoq", "kontrastni yoq")
        of("high contrast off", "yuqori kontrastni o'chir", "kontrastni o'chir")
        of("colours on", "ranglarni ayt", "ranglarni yoq", "rangini ayt")
        of("colours off", "ranglarni aytma", "ranglarni o'chir", "rangini aytma")
        of("speak results on", "natijalarni ayt", "natijalarni yoq")
        of("speak results off", "natijalarni aytma", "natijalarni o'chir")
        of("read what i touch on", "bosganimni o'qi", "bosganimni ayt", "tekkan narsamni o'qi")
        of("read what i touch off", "bosganimni o'qima", "bosganimni aytma")
        of("model accurate", "aniq model", "modelni aniq qil", "aniq modelni tanla")
        of("model fast", "tez model", "modelni tez qil", "tez modelni tanla")
        of("model light", "yengil model", "yengil modelni tanla")
        of("more sure", "aniqroq ayt", "ishonchliroq", "ishonchni oshir", "kamroq ayt", "faqat aniq bilganingni ayt")
        of("less sure", "ko'proq ayt", "ishonchni kamaytir", "hammasini aytaver")
    }
}
