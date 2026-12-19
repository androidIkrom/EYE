package com.nungil.core.scan

import com.nungil.contract.Facing
import com.nungil.contract.Lang
import com.nungil.contract.ScanMode
import com.nungil.core.lang.Josa
import com.nungil.core.lang.Uz

/** Every other sentence the scan screens speak, in English and Korean (해요체). */
object ScanPhrases {
    private fun pick(lang: Lang, en: String, ko: String, uz: String) = lang.pick(en, ko, uz)

    fun intro(mode: ScanMode, lang: Lang): String = when (mode) {
        ScanMode.FULL -> pick(lang, "Hold the phone upright and turn slowly in a full circle.", "휴대폰을 세우고 천천히 한 바퀴 돌아 주세요.", "Telefonni tik ushlang va sekin to‘liq aylaning.")
        ScanMode.LIVE -> pick(lang, "Point the phone around. I will say what I find.", "휴대폰을 천천히 움직여 보세요. 찾는 대로 알려 드릴게요.", "Telefonni atrofga qarating. Topganlarimni aytib turaman.")
    }

    /** "Live scan" said while Live runs: Live goes on, it does not open again (live-quality plan, Task 7). */
    fun liveAlreadyOn(lang: Lang) = pick(lang, "Live scan is already on.", "실시간 안내가 이미 켜져 있어요.", "Jonli skaner allaqachon yoqilgan.")

    fun slowDown(lang: Lang) = pick(lang, "Slow down.", "천천히 돌아 주세요.", "Sekinroq aylaning.")

    fun noCompass(lang: Lang) = pick(lang, "Compass not available. Switching to live scan.", "나침반을 쓸 수 없어서 실시간 안내로 바꿀게요.", "Kompas ishlamayapti. Jonli skanerga o‘taman.")

    fun stopped(lang: Lang) = pick(lang, "Stopped.", "멈췄어요.", "To‘xtadi.")

    fun cameraNeeded(lang: Lang) = pick(lang, "To see what is around you, allow the camera.", "주변을 보려면 카메라를 허용해 주세요.", "Atrofingizni ko‘rish uchun kameraga ruxsat bering.")

    fun cameraProblem(lang: Lang) = pick(lang, "The camera has a problem. Go back and try again.", "카메라에 문제가 있어요. 뒤로 갔다가 다시 해 주세요.", "Kamerada nosozlik bor. Orqaga qaytib, qayta urinib ko‘ring.")

    fun cameraSwitched(facing: Facing, lang: Lang) = when (facing) {
        Facing.FRONT -> pick(lang, "Front camera.", "전면 카메라예요.", "Old kamera.")
        Facing.BACK -> pick(lang, "Back camera.", "후면 카메라예요.", "Orqa kamera.")
    }

    /** [name] is a COCO display name or an English ImageNet word (the classifier has no Korean names). */
    fun looksLike(name: String, lang: Lang) =
        pick(lang, "It looks like ${SummaryBuilder.article(name)} $name.", "$name 같아요.", "Bu ${Uz.ga(name)} o‘xshaydi.")

    fun unknownThing(lang: Lang) = pick(lang, "I can't tell what this is.", "무엇인지 모르겠어요.", "Bu nimaligini ayta olmayman.")

    fun thisIs(name: String, lang: Lang) =
        pick(lang, "This is $name.", name + if (Josa.hasBatchim(name)) "이에요." else "예요.", "Bu $name.")

    fun unknownPerson(lang: Lang) = pick(lang, "I don't know this person.", "누군지 모르겠어요.", "Bu odamni tanimayman.")

    fun nobody(lang: Lang) = pick(lang, "I don't see anyone.", "사람이 보이지 않아요.", "Hech kim ko‘rinmayapti.")

    /** "What / who is this" before the camera has given a frame. */
    fun nothingYet(lang: Lang) = pick(lang, "I can't see anything yet.", "아직 아무것도 안 보여요.", "Hali hech narsa ko‘rinmayapti.")

    /** "Front camera" on a screen with the back camera only (Walk: ARCore owns it). */
    fun backCameraOnly(lang: Lang) = pick(lang, "Only the back camera works here.", "여기서는 뒤 카메라만 쓸 수 있어요.", "Bu yerda faqat orqa kamera ishlaydi.")

    /** A camera screen's work paused by "stop"; one more "stop" leaves the screen. */
    fun paused(lang: Lang) = pick(lang, "Paused.", "잠시 멈췄어요.", "To‘xtatib turildi.")
}
