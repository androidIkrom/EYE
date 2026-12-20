package com.nungil.core.devices

import com.nungil.contract.Lang

/** What the app says about the glasses and the headphones. */
object DevicePhrases {
    fun headsetOn(name: String, mic: Boolean, lang: Lang): String {
        val called = named(name, lang)
        return if (mic) {
            lang.pick("Headphones connected$called. I speak and listen through them.", "이어폰이 연결됐어요$called. 이어폰으로 말하고 들을게요.", "Quloqchin ulandi$called. Ovoz ham, mikrofon ham quloqchinda.")
        } else {
            lang.pick("Headphones connected$called. I speak through them and listen through the phone.", "이어폰이 연결됐어요$called. 소리는 이어폰으로, 마이크는 휴대폰으로 쓸게요.", "Quloqchin ulandi$called. Ovoz quloqchinda, mikrofon telefonda.")
        }
    }

    fun headsetOff(lang: Lang) = lang.pick(
        "Headphones disconnected. I speak through the phone.", "이어폰 연결이 끊겼어요. 휴대폰으로 말할게요.", "Quloqchin uzildi. Endi telefondan gapiraman.",
    )

    fun noHeadset(lang: Lang) = lang.pick("No headphones are connected.", "연결된 이어폰이 없어요.", "Quloqchin ulanmagan.")

    fun headsetMicFailed(lang: Lang) = lang.pick(
        "The headphones' microphone did not open. I listen through the phone.", "이어폰 마이크가 열리지 않았어요. 휴대폰 마이크로 들을게요.",
        "Quloqchin mikrofoni ochilmadi. Telefon mikrofonidan eshitaman.",
    )

    fun headsetMic(lang: Lang) = lang.pick("I listen through the headphones.", "이어폰 마이크로 들을게요.", "Quloqchin mikrofonidan eshitaman.")
    fun phoneMic(lang: Lang) = lang.pick("I listen through the phone.", "휴대폰 마이크로 들을게요.", "Telefon mikrofonidan eshitaman.")

    fun openBluetooth(lang: Lang) = lang.pick(
        "Put the headphones in pairing mode and choose them in the list. Then come back here.",
        "이어폰을 연결 모드로 켜고 목록에서 고른 다음, 다시 돌아오세요.",
        "Quloqchinni ulanish holatiga o‘tkazing va ro‘yxatdan tanlang. Keyin ilovaga qayting.",
    )

    fun glassesInUse(lang: Lang) = lang.pick("I see through the glasses now.", "이제 안경 카메라로 볼게요.", "Endi ko‘zoynak kamerasidan qarayapman.")

    fun glassesLost(lang: Lang) = lang.pick(
        "The glasses do not answer. I use the phone's camera.", "안경이 응답하지 않아요. 휴대폰 카메라를 쓸게요.",
        "Ko‘zoynak javob bermayapti. Telefon kamerasidan qarayapman.",
    )

    fun glassesOff(lang: Lang) = lang.pick("The glasses are off. I use the phone's camera.", "안경을 껐어요. 휴대폰 카메라를 쓸게요.", "Ko‘zoynak o‘chirildi. Telefon kamerasidan foydalanaman.")

    fun looking(lang: Lang) = lang.pick("Looking for the glasses. Wait a moment.", "안경을 찾고 있어요. 잠시만요.", "Ko‘zoynakni qidiryapman. Biroz kuting.")

    fun connecting(lang: Lang) = lang.pick("Connecting to the glasses.", "안경에 연결하고 있어요.", "Ko‘zoynakka ulanyapman.")

    fun connected(lang: Lang) = lang.pick("The glasses are connected. I see through them.", "안경이 연결됐어요. 안경 카메라로 볼게요.", "Ko‘zoynak ulandi. Endi undan qarayman.")

    /** A number read out digit by digit helps nobody: a camera without a name is just that. */
    fun found(name: String?, lang: Lang) = lang.pick(
        "I found ${name ?: "a camera on this Wi-Fi"}. Connect? Say yes or no.",
        "${name ?: "이 와이파이에서 카메라를"} 찾았어요. 연결할까요? 네, 아니요로 답해 주세요.",
        "${name ?: "Shu Wi-Fi da kamera"} topildi. Ulaymi? Ha yoki yo‘q deng.",
    )

    fun foundMany(count: Int, lang: Lang) = lang.pick("I found $count cameras. Choose yours in the list.", "카메라 ${count}개를 찾았어요. 목록에서 골라 주세요.", "$count ta kamera topildi. O‘zingiznikini ro‘yxatdan tanlang.")

    fun notFound(lang: Lang) = lang.pick(
        "No glasses found. Turn them on and connect the phone to their Wi-Fi, or put both on the same Wi-Fi. Then search again.",
        "안경을 찾지 못했어요. 안경을 켜고 안경 와이파이에 연결하거나, 둘 다 같은 와이파이에 연결한 뒤 다시 찾아 주세요.",
        "Ko‘zoynak topilmadi. Uni yoqing va telefonni ko‘zoynakning Wi-Fi tarmog‘iga ulang yoki ikkalasini bitta Wi-Fi ga ulang. Keyin qayta qidiring.",
    )

    fun noAnswer(lang: Lang) = lang.pick(
        "No picture from this address. Check that the glasses are on and on the same Wi-Fi.", "이 주소에서 화면이 오지 않아요. 안경이 켜져 있고 같은 와이파이인지 확인해 주세요.",
        "Bu manzildan rasm kelmadi. Ko‘zoynak yoqilganini va Wi-Fi bir xil ekanini tekshiring.",
    )

    fun badAddress(lang: Lang) = lang.pick(
        "This is not the address of a device on your Wi-Fi. It looks like 192.168.4.1.", "같은 와이파이에 있는 기기 주소가 아니에요. 192.168.4.1 같은 주소예요.",
        "Bu Wi-Fi tarmog‘ingizdagi qurilma manzili emas. Manzil 192.168.4.1 ga o‘xshaydi.",
    )

    fun notSetUp(lang: Lang) = lang.pick("No glasses are set up yet.", "아직 등록된 안경이 없어요.", "Ko‘zoynak hali ulanmagan.")

    fun cancelled(lang: Lang) = lang.pick("All right, not connected.", "네, 연결하지 않을게요.", "Xo‘p, ulamadim.")

    fun testSound(lang: Lang) = lang.pick("This is how I sound.", "이렇게 들려요.", "Ovozim shunday eshitiladi.")

    /** ": Galaxy Buds", or nothing when the phone does not say. */
    private fun named(name: String, lang: Lang): String =
        if (name.isBlank()) "" else if (lang == Lang.KO) " ($name)" else ": ${name.trim()}"
}
