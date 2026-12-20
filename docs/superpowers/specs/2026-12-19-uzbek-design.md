# Uzbek: design

Approved in conversation on 2026-12-19: the whole app in Uzbek, beside English and Korean.

## What the user gets

- Every screen, spoken sentence and voice command in Uzbek, in today's Latin alphabet (o‘, g‘, sh, ch).
- The app opens in Uzbek when the phone is in Uzbek; otherwise it is chosen in Settings or by voice.
- The wake word is "Eye", as in English; "Eye, to‘xta" puts the app to sleep. The Uzbek recognizer writes it "ay" or
  "ayt", and the voice is given "ay" to say.
- Recognition works offline with nothing to install. Speech needs the free RHVoice app and one of its Uzbek voices.
- In Uzbekistan the place search knows Uzbek cities and districts, and "save" is no longer heard as Seoul.

## Why not Android's own speech

Checked on a phone with Android 15: Google's engine has no Uzbek voice, and its offline recognition has no Uzbek. For the
blind user of this app both must work without the network.

| Part | Chosen | Why |
|---|---|---|
| Speech | RHVoice, installed separately | Offline, natural enough, read our sentences right. GPL app, voices CC BY-NC-SA 4.0: not put in our APK |
| Recognition | Vosk small Uzbek model in the APK | Offline, Apache 2.0, 51 MB. Grammar mode was dropped: it turned unknown words into wrong commands |

## How it works

- `Lang.UZ` and `Lang.pick(en, ko, uz)` carry the sentences; a missing branch does not compile.
- `UzCommands.english` turns what was heard into the English command the parsers already know ("sumkamni top" is "find
  sumkam"), so no parser had to learn Uzbek. Names are passed on as they were said. A long phrase may be one or two letters
  off and an ending may stand apart, as the recognizer writes them. MainActivity applies it only while the app is in Uzbek.
- `UzbekRecognizer` gives VoiceInput the same callbacks as Android's recognizer. The model is unpacked once into the
  no-backup folder. When it cannot start, the app says so and listens in English.
- A second Vosk recognizer hears the same sound and looks only for the app's commands (`UzGrammar`, phrases in `UzPhrases`).
  Words the model's dictionary lacks ("saqlanganlar") are listened for as two it has. Its answer counts only when it is a
  listed phrase and the free recognizer heard something like it and not much longer. Measured on 662 synthetic phrases: 547 to 624 right, and
  238 to 474 with a changed voice and noise; 7 of 238 pieces of real talk (FLEURS) taken for a command while awake
  (4 before), none woke the app. Real users' commands are not measured yet.
- "Eye" alone wakes the app only as the first guess or the dictionary's. After two "Tushunmadim." with no command between
  them the next waits a minute: it is a talk in the room.
- `Uz.spoken` spells abbreviations for the voice ("QR" was read as "teri").
- Dilnavoz is the preferred Uzbek voice, at 93% of the phone's speech rate and 94% of its pitch; any other Uzbek
  voice is used as it is when she is missing.
- `TtsSpeaker` uses RHVoice's engine for Uzbek. Without the engine or its Uzbek voice it goes back to the phone's engine,
  says so in English and looks again every time the app comes to the front.
- Echo: the app's own words are compared with apostrophes removed and Uzbek numbers as digits.

## Wording found by listening (the voice, then the recognizer on it)

- "1,2 kilometr" was read "one two": now "1 kilometr 200 metr".
- "13 T avtobus" sounded like "thirteen buses": now "13 T raqamli avtobus".
- "05:35" was read with a zero: now "5:35".

## Checked

Unit tests; a spoken round trip on the emulator (`UzbekSpeechTest`: RHVoice says 42 commands, the app's recognizer hears
them, 41 right at the first guess with each of two voices); a tour of the app's screens by Uzbek commands; the missing voice.

## Not checked

People's voices, noise and the street; the microphone on a phone; the warnings read by a native speaker who is blind.
