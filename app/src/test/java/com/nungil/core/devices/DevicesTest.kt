package com.nungil.core.devices

import com.nungil.contract.Dest
import com.nungil.contract.Lang
import com.nungil.contract.VoiceCommand
import com.nungil.core.lang.Uz
import com.nungil.core.voice.UzCommands
import com.nungil.core.voice.VoiceCommandParser
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.net.InetAddress

class CameraAddressTest {
    @Test fun aNumberIsEnough() {
        val urls = CameraAddress.candidates(" 192.168.4.1 ")
        assertEquals("http://192.168.4.1:81/stream", urls.first())
        assertTrue("http://192.168.4.1:8080/video" in urls)
        assertTrue(urls.any { it.startsWith("rtsp://192.168.4.1") })
    }

    @Test fun whatIsGivenIsKept() {
        assertEquals(listOf("rtsp://10.0.0.5:554/live/1"), CameraAddress.candidates("rtsp://10.0.0.5:554/live/1"))
        assertEquals(listOf("http://10.0.0.5/cam"), CameraAddress.candidates("10.0.0.5/cam"))
        assertEquals("http://10.0.0.5:9000/stream", CameraAddress.candidates("http://10.0.0.5:9000").first())
        assertEquals(listOf("http://eye.local:81/stream"), CameraAddress.candidates("HTTP://Eye.local:81/stream"))
    }

    /** Nothing beyond the local network, whatever it is called. */
    @Test fun farAddressesAreRefused() {
        for (far in listOf("8.8.8.8", "example.com", "http://cam.example.com/stream", "https://192.168.4.1", "172.32.0.1", "192.168.4.300", "", "?", "192.168.4.1:99999", ".local")) {
            assertEquals(far, emptyList<String>(), CameraAddress.candidates(far))
        }
        assertFalse(CameraAddress.isLocal(InetAddress.getByName("8.8.8.8")))
        assertTrue(CameraAddress.isLocal(InetAddress.getByName("172.16.3.4")))
    }

    /** "192.168.4.1@8.8.8.8" is the machine 8.8.8.8. */
    @Test fun aDisguisedAddressIsSeenThrough() {
        assertEquals(emptyList<String>(), CameraAddress.candidates("http://192.168.4.1@8.8.8.8/stream"))
        assertEquals("8.8.8.8", CameraAddress.host("http://192.168.4.1@8.8.8.8/stream"))
    }

    @Test fun passwordsAreNotShown() {
        val url = CameraAddress.candidates("rtsp://me:secret@192.168.1.9/live").single()
        assertEquals("me:secret", CameraAddress.credentials(url))
        assertEquals("rtsp://192.168.1.9/live", CameraAddress.shown(url))
        assertEquals("rtsp://me:secret@10.1.1.1/live", CameraAddress.withHost(url, "10.1.1.1"))
        assertEquals("http://eye:81/stream", CameraAddress.shown("http://eye:81/stream"))
    }
}

class MjpegStreamTest {
    private fun jpeg(vararg inside: Int) = byteArrayOf(-1, 0xD8.toByte(), *inside.map { it.toByte() }.toByteArray(), -1, 0xD9.toByte())

    private fun stream(vararg parts: Any) =
        MjpegStream(ByteArrayInputStream(parts.fold(ByteArray(0)) { all, p -> all + if (p is ByteArray) p else (p as String).toByteArray() }), maxBytes = 1000)

    @Test fun picturesWithAndWithoutALength() {
        // An end mark inside: the thumbnail many cameras put in. The length says where the picture really ends.
        val a = jpeg(1, 0xFF, 0xD9, 2)
        val b = jpeg(3, 4, 5)
        val s = stream(
            "--frame\r\nContent-Type: image/jpeg\r\nContent-Length: ${a.size}\r\n\r\n", a,
            "\r\n--frame\r\nContent-Type: image/jpeg\r\n\r\n", b, "\r\n--frame--",
        )
        assertArrayEquals(a, s.next())
        assertArrayEquals(b, s.next())
        assertNull(s.next())
    }

    @Test fun aCutPictureIsNone() = assertNull(stream("content-length: 500\r\n\r\n", jpeg(1, 2)).next())

    @Test fun aPictureWithoutAnEndIsRefused() {
        val body = byteArrayOf(-1, 0xD8.toByte()) + ByteArray(3000)
        assertThrows(IOException::class.java) { stream(body).next() }
        assertThrows(IOException::class.java) { stream("Content-Length: 99999999\r\n\r\n", body).next() }
    }

    @Test fun anOldPictureIsKnown() {
        val one = jpeg(1, 2, 3)
        val s = stream(one, "\r\n", one, "\r\n", one)
        s.next()
        assertTrue(s.behind)
        s.next()
        s.next()
        assertFalse(s.behind)
    }
}

class SourcePolicyTest {
    @Test fun theFirstPictureMayTakeLonger() {
        val p = SourcePolicy(0)
        assertEquals(Source.GLASSES, p.tick(4_900))
        assertEquals(Source.PHONE, p.tick(5_000))
    }

    /** The last screen found no glasses: this one begins with the phone and still takes them when they come. */
    @Test fun glassesLeftAtHomeCostNoTime() {
        val p = SourcePolicy(0, Source.PHONE)
        assertEquals(Source.PHONE, p.tick(0))
        for (t in 1_000L..4_000L step 100) p.onFrame(t)
        assertEquals(Source.GLASSES, p.tick(4_000))
    }

    @Test fun thePhoneTakesOverAndTheGlassesComeBackWhenSteady() {
        val p = SourcePolicy(0)
        for (t in 0L..2_000L step 100) p.onFrame(t)
        assertEquals("a short gap", Source.GLASSES, p.tick(4_900))
        assertEquals(Source.PHONE, p.tick(5_000))
        // One picture, then nothing: not back yet.
        p.onFrame(6_000)
        assertEquals(Source.PHONE, p.tick(6_500))
        assertEquals(Source.PHONE, p.tick(9_500))
        for (t in 10_000L..12_900L step 100) p.onFrame(t)
        assertEquals(Source.PHONE, p.tick(12_900))
        p.onFrame(13_000)
        assertEquals(Source.GLASSES, p.tick(13_000))
    }
}

class YuvTest {
    @Test fun greyRedAndCrop() {
        // 4 x 2, rows 6 bytes apart, colours side by side (pixel stride 2) as most decoders give them.
        val y = ByteArray(12) { 126 }
        y[2] = 81
        val u = byteArrayOf(-128, 0, 90, 0)
        val v = byteArrayOf(-128, 0, 240.toByte(), 0)
        val out = IntArray(2)
        Yuv.toArgb(Plane(y, 6, 1), Plane(u, 4, 2), Plane(v, 4, 2), left = 1, top = 0, width = 2, height = 1, out = out)
        assertEquals(0xFF808080.toInt(), out[0])
        val (r, g, b) = listOf(out[1] shr 16 and 255, out[1] shr 8 and 255, out[1] and 255)
        assertTrue("$r $g $b", r > 245 && g < 10 && b < 10)
    }
}

class DeviceAskTest {
    private fun uz(text: String) = DeviceAsk.of(UzCommands.english(text))

    @Test fun english() {
        assertEquals(DeviceAsk.PAGE, DeviceAsk.of("Devices"))
        assertEquals(DeviceAsk.GLASSES_ON, DeviceAsk.of("Connect the glasses"))
        assertEquals(DeviceAsk.GLASSES_ON, DeviceAsk.of("please connect my smart glasses"))
        assertEquals(DeviceAsk.GLASSES_OFF, DeviceAsk.of("use the phone camera"))
        assertEquals(DeviceAsk.GLASSES_STATE, DeviceAsk.of("are my glasses connected?"))
        assertEquals(DeviceAsk.HEADSET_CONNECT, DeviceAsk.of("connect bluetooth"))
        assertEquals(DeviceAsk.HEADSET_STATE, DeviceAsk.of("are the headphones connected"))
        assertEquals(DeviceAsk.PHONE_MIC, DeviceAsk.of("use the phone microphone"))
    }

    @Test fun korean() {
        assertEquals(DeviceAsk.GLASSES_ON, DeviceAsk.of("안경 연결해 줘"))
        assertEquals(DeviceAsk.GLASSES_STATE, DeviceAsk.of("안경 연결됐어?"))
        assertEquals(DeviceAsk.HEADSET_CONNECT, DeviceAsk.of("블루투스 연결"))
        assertNull(DeviceAsk.of("안경 찾아줘"))
        assertNull(DeviceAsk.of("내 안경 어디 있어"))
    }

    @Test fun uzbek() {
        assertEquals(DeviceAsk.PAGE, uz("qurilmalarni oching"))
        assertEquals(DeviceAsk.GLASSES_ON, uz("ko‘zoynakni ula"))
        assertEquals(DeviceAsk.GLASSES_ON, uz("Eye ko‘zoynakni ulang".substringAfter(' ')))
        assertEquals(DeviceAsk.GLASSES_OFF, uz("ko‘zoynakni uz"))
        assertEquals(DeviceAsk.GLASSES_OFF, uz("telefon kamerasi"))
        assertEquals(DeviceAsk.GLASSES_STATE, uz("ko‘zoynak ulanganmi"))
        assertEquals(DeviceAsk.HEADSET_CONNECT, uz("quloqchinni ula"))
        assertEquals(DeviceAsk.HEADSET_MIC, uz("quloqchindan eshit"))
        assertEquals(DeviceAsk.PHONE_MIC, uz("telefondan eshit"))
    }

    /** A pair of glasses and headphones are also things people lose, and save under a name. */
    @Test fun lookingForThemIsASearch() {
        for (said in listOf("find my glasses", "where are my glasses", "find my headphones")) assertNull(said, DeviceAsk.of(said))
        assertNull(uz("ko‘zoynagimni top"))
        val search = VoiceCommandParser.parse(UzCommands.english("ko'zoynakni top"))
        assertTrue("$search", (search as? VoiceCommand.Go)?.dest is Dest.Search)
        assertEquals("delete ko‘zoynak", UzCommands.english("ko‘zoynakni o‘chir"))
        assertNull(uz("telefonim qayerda"))
    }
}

class DevicePhrasesTest {
    @Test fun foreignWordsAreSaidAsPeopleSayThem() {
        assertEquals("blutuzni yoqing, vayfay ga ulang", Uz.spoken("Bluetoothni yoqing, Wi-Fi ga ulang"))
    }

    @Test fun aNameIsSaidOnlyWhenThereIsOne() {
        assertEquals("Quloqchin ulandi: Galaxy Buds. Ovoz ham, mikrofon ham quloqchinda.", DevicePhrases.headsetOn("Galaxy Buds", true, Lang.UZ))
        assertEquals("Headphones connected. I speak through them and listen through the phone.", DevicePhrases.headsetOn(" ", false, Lang.EN))
    }
}
