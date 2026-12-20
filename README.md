# eye (눈길)

[![license: AGPL-3.0](https://img.shields.io/badge/license-AGPL--3.0-green.svg)](LICENSE)
[![android](https://img.shields.io/badge/android-7.0%2B-3DDC84.svg)](app/build.gradle)
[![kotlin](https://img.shields.io/badge/kotlin-2.1.0-blue.svg)](build.gradle)
[![languages](https://img.shields.io/badge/languages-english%20%7C%20korean%20%7C%20uzbek-orange.svg)](app/src/main/res-i)

**an android scene assistant for blind and low-vision users, with vision processing on the device.**

eye describes nearby objects, helps find people and belongings, reads printed text and codes, and provides walking alerts. camera, compass and depth information become spoken guidance, captions, beeps and vibration. the interface supports english, korean and uzbek, voice commands and TalkBack.

> “around you: three blue chairs in front; a black laptop on your right.”

---

## ✨ features

- **look around:** turn once for a 360° scene summary with object counts, directions and colours.
- **live scan:** hear objects as the camera detects them.
- **find something:** locate object types, saved people and saved belongings using directional beeps and vibration.
- **saved recognition:** enrol faces and objects, then hear their names during scans.
- **reader:** read printed latin text, QR codes and barcodes aloud.
- **walk mode:** receive obstacle, wall, step and stair alerts, with ARCore depth where supported.
- **saved places:** remember locations and use route guidance or a direction beacon.
- **voice control:** use english, korean or uzbek commands with the wake word “Eye” (“눈길아” in korean).
- **accessible interface:** 64 dp touch targets, captions, spoken labels, and light, dark and high-contrast themes.
- **weather and clock:** view or hear the time, date and local weather from the home screen.

vision models run locally. weather updates and online walking routes use the network; offline speech in english and korean depends on the recognition engine and language packs installed on the phone. uzbek recognition is inside the app; the uzbek voice comes from the free RHVoice app.

---

## 🏁 open data challenge 2026

this app existed before the hackathon. it was built from september 2026 onwards, and its state before the event is tagged [`pre-hackathon`](https://github.com/androidIkrom/EYE/tree/pre-hackathon). hackathon work, an open data layer for public transport in tashkent, goes on the `open-data-challenge` branch.

commit dates up to that tag were rewritten when the history was moved to this repository, so they do not show when the code was written.

---

## 📦 installation

### requirements

- android studio, or JDK 17 with the android command-line tools.
- android SDK 35, NDK 28.2.13676358 and CMake 3.22.1.
- an android 7.0+ phone (API 24+) with a camera; a compass and gyroscope support directional scanning.
- an ARCore depth-capable device for depth-based walking alerts.
- internet access for the initial Gradle dependencies and model downloads.

### clone and build

```powershell
git clone https://github.com/androidIkrom/EYE.git
cd EYE
```

open the project in android studio and let it configure the SDK, or create `local.properties` in the project root:

```properties
sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk
```

build a debug APK:

```powershell
.\gradlew.bat :app:assembleDebug
```

with USB debugging enabled and the phone connected:

```powershell
.\gradlew.bat :app:installDebug
```

Gradle downloads the configured models into `app/src/main/assets/` on the first build. model files are excluded from git. see the [build guide](docs/build-guide.md) for additional setup details.

### phone setup

1. grant camera and microphone permissions; allow location for weather and saved places.
2. install english and korean text-to-speech voices as needed. for uzbek, install [RHVoice](https://f-droid.org/packages/com.github.olga_yakovleva.rhvoice.android/) and download an uzbek voice in it once; the app prefers Dilnavoz and uses any other when she is missing (settings has a button for it while the voice is missing).
3. install offline speech recognition language packs if supported by the phone's recognition service. uzbek needs none.
4. hold the phone upright when scanning so camera directions match the heading calculations.

## 📚 dependencies

android dependencies are resolved by Gradle. versions below come from [app/build.gradle](app/build.gradle) and [build.gradle](build.gradle).

| component | version / purpose |
|---|---|
| kotlin / android Gradle plugin | 2.1.0 / 8.11.0 |
| Java / android SDK | 17 / compile and target API 35 |
| CameraX | 1.4.2 — camera capture |
| MediaPipe tasks vision | 1.0.0 — detection, classification and embeddings |
| LiteRT and GPU delegate | 1.4.2 — TensorFlow Lite model execution |
| ML Kit | face detection 16.1.7, text recognition 16.0.1, barcode scanning 17.3.0 |
| ARCore | 1.49.0 — walking depth |
| Vosk android / small uzbek model | 0.3.75 / 0.22 — offline uzbek speech recognition |
| Room | 2.7.2 — local persistence |
| Navigation | 2.8.9 — screen navigation |
| Material components | 1.12.0 — interface components |

## 🧠 vision models

| task | model / engine |
|---|---|
| object detection | YOLO26n, EfficientDet-Lite2, EfficientDet-Lite0 or SSD MobileNet V2 |
| face detection and recognition | ML Kit + FaceNet-512 |
| object recognition | MobileNetV3 embeddings |
| image classification | EfficientNet-Lite0 |
| interactive segmentation | MediaPipe magic touch |
| text and code reading | ML Kit text recognition and barcode scanning |

YOLO26 is the default detector setting. its model is exported separately using [tools/yolo26/export.py](tools/yolo26/export.py), which documents the Linux, macOS and WSL setup. if the YOLO model is absent, the app falls back to EfficientDet-Lite2.

## ⚙️ configuration

### optional walking routes

add an openrouteservice key to the git-ignored `local.properties` file:

```properties
ORS_API_KEY=your-key
```

without a key, saved-place guidance uses an offline direction beacon. online routes require connectivity and a location fix.

### going somewhere

open it with the "go somewhere" card on the home screen, or say "navigation" or "go to" and a place. the page has the search, buttons for home, the nearest bus stop, metro, pharmacy, clinic and hospital, the saved places and the last five destinations (touch and hold one to delete it).

on the way the app says every turn, the direction each ten seconds and the distance and time left each minute, beside the obstacle warnings. the buttons ask how far, which way, repeat, the whole route and where am i; the same questions work by voice. one long vibration is a left turn, two are a right turn, and a short pulse means the phone points along the way. when the route is left a new one is fetched; without a network the direction beacon guides and the route is asked for again each minute. the screen has to stay on and the app open: the camera watches for obstacles.

### glasses and headphones

open settings, “glasses and headphones”, or say “devices”. bluetooth headphones work as soon as they are paired: the app speaks through them and, with the switch on, listens through them. a camera on glasses is found on the same wi-fi (mjpeg or rtsp, for example an esp32-cam) and is then used by scanning, finding and reading; the phone's camera takes over when the glasses stop answering. walk mode always uses the phone's camera.

no glasses at hand: `python tools/glasses/fake_glasses.py PICTURES` makes the computer a pair for the emulator. see [docs/glasses.md](docs/glasses.md) for how it works, what has not been tried on real devices, and how to add another kind.

### nearby places in Tashkent

say "nearest bus stop", "nearest metro", "nearest pharmacy", "nearest clinic" or "nearest hospital", or a place name in go mode. places come from `app/src/main/assets/places.tsv` and are found offline; walking routes still need the key above and a connection. update the file with:

```bash
python tools/places/make_places.py
```

place data is © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright), available under the [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). the file is a derived database under the same license. coverage is incomplete and opening hours are not included.

### official bus routes

say "when does bus 12 run", "last bus 12", "how often is bus 12" or "where does bus 12 go" on any screen. on the read text screen, "which bus is this" looks for a route number with the camera. answers come from `app/src/main/assets/bus_routes.tsv`, made from dataset [1-003-0013](https://data.egov.uz/eng/data/610246512a2e256d868e82a6) of the state open data portal data.egov.uz (Ministry of Transport of Uzbekistan), and work offline. it is the planned timetable: the app cannot know where a bus is. update the file with:

```bash
python tools/places/make_bus_routes.py
```

### app settings

use the settings screen to change language, theme, detection model and scan preferences. voice controls also allow language switching and microphone control.

### uzbek

the app opens in uzbek when the phone's language is uzbek, or choose it in settings or by saying “uzbek” / “o‘zbekcha”. what was heard in uzbek is turned into the matching english command (`core/voice/UzCommands.kt`), so every screen understands it. android has no offline uzbek recognition or voice of its own, so recognition uses Vosk and speech uses RHVoice; without its voice the app says so and speaks english.

### builds without model downloads

use `-PskipModels` for development checks that do not need model inference:

```powershell
.\gradlew.bat :app:compileDebugKotlin -PskipModels
```

this skips model downloads; it does not supply missing model assets for device use.

## 🎙️ usage and voice commands

use home to open **look around**, **find something**, **saved**, **live scan** or **walk mode**. history and settings are also available from home.

say “Eye” or “눈길아” before a command. a wake word and command can be spoken together, for example “Eye, saved”.

| english | 한국어 | o‘zbekcha | action |
|---|---|---|---|
| look around / full scan | 주변 둘러보기 | atrofga qara | start a 360° scan |
| live scan | 실시간 안내 | jonli skaner | announce nearby objects |
| find my bag | 가방 찾아줘 | sumkamni top | find a target with beeps |
| saved | 저장한 것 | saqlanganlar | open saved people and objects |
| add person Ali | 사람 추가 민준 | Ali ismli odam qo‘sh | enrol a person |
| walk mode | 걷기 모드 | yurish rejimi | start walking alerts |
| save this place as home | 여기를 집으로 저장해 줘 | buni uy deb saqla | save the current location |
| take me home | 집까지 안내해 줘 | meni uyga olib bor | guide to a saved place |
| read text | 글자 읽어 줘 | matnni o‘qi | open the reader |
| who is this / what is this | 누구야 / 이게 뭐야 | bu kim / bu nima | recognise a person or object |
| repeat / stop / back / help | 다시 / 멈춰 / 뒤로 가 / 도움말 | takrorla / to‘xta / orqaga / yordam | control the current screen |
| nearest bus stop | 가까운 버스 정류장 | eng yaqin bekat | guide to the nearest stop |
| last bus 12 | 12번 버스 막차 | o‘n ikkinchi avtobus qachongacha yuradi | answer from the timetable |
| which bus is this | 이 버스 몇 번이야 | bu qaysi avtobus | read the number on a bus |
| Korean / English | 한국어 / 영어 | inglizcha / koreyscha / o‘zbekcha | switch language |
| stop listening | 듣기 중지 | mikrofonni o‘chir | turn off the microphone |

tap the microphone button to speak; long-press it to toggle always-on voice listening. spoken output also appears in the caption bar.

## 📁 project structure

```text
app/src/main/
├── java/com/nungil/
│   ├── core/       # pure Kotlin rules: scanning, matching, voice and walking
│   ├── contract/   # shared interfaces and navigation destinations
│   ├── shell/      # activity, home and app coordination
│   ├── scan/       # camera, shared detectors and scan screens
│   ├── search/     # finding targets
│   ├── people/     # face recognition
│   ├── items/      # saved object recognition
│   ├── reader/     # text and code reading
│   ├── speech/     # speech recognition and spoken output
│   ├── weather/    # weather and clock controls
│   └── data/       # settings and persistence
├── res-a/          # scan resources
├── res-i/          # interface, voice and walking resources
├── res-y/          # search, saved and reader resources
└── assets/         # local models, downloaded or exported
app/src/test/       # JVM unit tests
app/src/androidTest/ # device tests
baselineprofile/    # baseline profile generation
tools/              # model export and diagnostic tools
docs/               # build, design and implementation documentation
```

## 🧪 testing

run a focused saved-feature regression check:

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "com.nungil.core.saved.*" -PskipModels
```

run the complete JVM tests when needed:

```powershell
.\gradlew.bat :app:testDebugUnitTest -PskipModels
```

check compilation and android lint:

```powershell
.\gradlew.bat :app:compileDebugKotlin :app:lintDebug -PskipModels
```

[CI](.github/workflows/ci.yml) runs JVM tests and a debug build for pull requests targeting `main`. device tests live in `app/src/androidTest/` and require a connected device or emulator; model and sensor checks need the corresponding assets and hardware.

## 📌 notes and limitations

- the reader currently uses latin text recognition; korean OCR needs an additional model.
- uzbek recognition was tested with computer voices on an emulator (41 of 42 commands right at the first guess, two voices), not yet with people or in the street.
- depth alerts depend on ARCore support. without usable depth, walking feedback is limited to detections.
- GPS is less reliable indoors; saved-place arrival accounts for reported location accuracy.
- ARCore scene semantics is disabled because of device-specific stability problems.
- walking alerts are assistive cues and never announce that a path is “safe”.
- weather comes from Open-Meteo; route requests use openrouteservice when configured.

## 📖 documentation

- [build guide](docs/build-guide.md) — setup, architecture and implementation details.
- [hackathon brief](docs/hackathon-brief.md) — product scope and engineering decisions.
- [glasses and headphones](docs/glasses.md) — connecting them, testing without them, adding another kind.
- [UI guide](docs/design/ui-guide.md) — design and accessibility conventions.
- [demo script](docs/design/demo-script.md) — demonstration flow.
- [team plan](docs/superpowers/plans/2026-09-24-00-team-plan.md) — original hackathon work split.

## 🙏 acknowledgements

- [MediaPipe](https://ai.google.dev/edge/mediapipe) — vision models and task APIs.
- [Ultralytics](https://github.com/ultralytics/ultralytics) — YOLO26 detection.
- [FaceRecognition_With_FaceNet_Android](https://github.com/shubham0204/FaceRecognition_With_FaceNet_Android) — FaceNet-512 model source.
- [Pretendard](https://github.com/orioncactus/pretendard) — interface font.
- [openrouteservice](https://openrouteservice.org) and OpenStreetMap contributors — routing and map data.
- [Open-Meteo](https://open-meteo.com) — weather data.
- [Vosk](https://alphacephei.com/vosk/) — uzbek speech recognition and its model.
- [RHVoice](https://github.com/RHVoice/RHVoice) — uzbek speech, installed separately.
- KRDS and the Wanted Design System — visual design references.

## ⚖️ license

eye is released under the **GNU Affero General Public License v3.0 (AGPL-3.0)**. see [LICENSE](LICENSE) for the terms.

YOLO26 is licensed under AGPL-3.0. MediaPipe models, the referenced FaceNet project, Vosk and its uzbek model use Apache-2.0; Pretendard uses the SIL Open Font License. RHVoice is a separate app and is not distributed here; its uzbek voices are CC BY-NC-SA 4.0 (non-commercial). third-party components retain their respective licences.
