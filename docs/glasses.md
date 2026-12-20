# Glasses and headphones

How the app connects to a camera that is not the phone's and to Bluetooth sound, what works today, and how to add a
new kind of glasses.

## What works

| Part | How | Notes |
|---|---|---|
| Camera on glasses | MJPEG over HTTP, or RTSP (H.264, H.265), on the same Wi-Fi | Looking around, live, find, read, learning things and faces |
| Sound | Any Bluetooth headphones or glasses with speakers | Android sends the sound there by itself |
| Microphone | Bluetooth call channel (HFP or LE Audio) | Switch on the devices screen; the phone's microphone when it does not open |
| Walk mode | Phone camera only | Step and wall warnings need ARCore's depth, which glasses do not have |

Open it from Settings, "Glasses and headphones", or say "devices" ("qurilmalar").

## Connecting

1. Turn the glasses on. Join their Wi-Fi, or put the glasses and the phone on the same Wi-Fi (the phone's own hotspot
   works too).
2. Press "Find the glasses", or say "connect the glasses" ("ko'zoynakni ula").
3. Answer "yes" to the camera that was found. Next time nothing has to be pressed.

The search tries two things only: the device whose Wi-Fi the phone is on, and cameras that announce themselves
(`_rtsp._tcp`, or `_http._tcp` with a name like "eye", "glass", "cam" or "esp"; a TXT entry `path` gives the path).
It does not try every address of a shared Wi-Fi, because those are other people's devices. If nothing is found, type the
address. `192.168.4.1` is enough: the usual ports and paths of ESP32-CAM, phone camera apps and mjpg-streamer are tried.

Only local addresses are opened, and redirects are not followed.

## When the picture stops

After 3 seconds without a picture (5 for the first one) the phone's camera takes over and the app says so. The glasses
are tried again in the background, and they come back after 3 steady seconds. See `SourcePolicy`.

## Without glasses

- `tools/glasses/fake_glasses.py` makes this computer a pair of glasses. In the emulator "Find the glasses" finds it.
- A second phone with a camera app that serves MJPEG or RTSP on the Wi-Fi.
- An ESP32-CAM with the `CameraWebServer` example that comes with its Arduino core: the stream is on port 81.

## Adding a kind of glasses

Implement `PictureSource` (`next()` gives the next picture as a bitmap and waits for it) and choose it in
`PictureSource.open`. Reconnecting, sharing between screens, turning the picture and falling back to the phone are
already there.

- **Meta (Ray-Ban, Oakley).** Their Device Access Toolkit is not used: its terms forbid use that would bring it under an
  open source licence, and this app is AGPL-3.0. Ask a lawyer, or Meta, before adding it. As Bluetooth headphones these
  glasses work already.
- **Mentra Live.** Streams out by RTMP, SRT or WebRTC, so the phone has to receive one of those: a new `PictureSource`.

## What was tried

In the emulator, with test servers on the computer (2026-12-20):

- MJPEG: finding the camera, connecting, live scanning, turning the picture, forgetting it.
- RTSP with H.264 at 1280x720: the connection and live scanning. H.265 was not tried.
- The stream was cut during live scanning: the phone's camera took over, and the glasses came back when it returned.
- `GlassesTest` (emulator only) repeats the connection, the loss, the return and reading a sign through the glasses.

## Not tried yet

- No real glasses: range, delay, battery and picture quality are unknown.
- No real Bluetooth headphones: the sound, the microphone channel and the switch back to the phone need a real pair.
- Cameras that announce themselves (`_rtsp._tcp`, `_http._tcp`): the fake glasses are found as the Wi-Fi's own device.
- The word "bluetooth" alone was not recognised in Uzbek with the test voice. "Bluetoothni yoq" and "bluetooth orqali
  ula" were.
