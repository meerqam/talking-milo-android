# Talking Milo

A virtual pet Android app starring Milo, an original cartoon cat. Talk to him and he talks back, pet him, feed him and dress him up. All art is drawn with Compose `Canvas` and vectors, and all sound effects are synthesized, so there are no image or audio files.

## Features

- **Talk-back:** listens for speech, then replays it as Squeaky Cat, Deep Bear or Robot, with lip sync. Push-to-Talk is available for noisy rooms.
- **Touch:** rub his head (purr, hearts), tickle his belly (giggle), poke his face (dizzy or sneeze), tap his feet or tail (annoyed hop). Each has haptics.
- **Care:** Hunger, Happiness, Energy and Cleanliness decay over real time. Feed, Drink, Wash and Sleep restore them. In every stat, higher is better.
- **Wardrobe:** earn coins from care and talking; buy four accessories and two extra rooms.
- **Settings:** voice, fine pitch, listening mode, mute effects, reset progress.

## Privacy

Microphone audio is processed temporarily in memory. It is never written to disk or sent anywhere. The app does not request the `INTERNET` permission, and only game progress and settings are stored. If you deny the microphone, touch and care still work.

## Architecture

MVVM with one-way data flow: the UI sends events to `MiloViewModel`, which publishes immutable state through `StateFlow`. Game rules, voice effects, voice activity detection and posing are plain Kotlin and unit tested on the JVM.

```
app/src/main/java/com/talkingmilo/app/
  domain/     stats, decay, coins, shop (pure Kotlin)
  data/       DataStore persistence
  audio/      VoiceCapture (VAD), VoiceProcessor, SfxSynth, VoiceEngine, SfxPlayer
  animation/  poses, reactions, touch hit-zones (pure Kotlin)
  viewmodel/  MiloViewModel
  ui/         Compose screen, Canvas drawing, sheets
app/src/test/ JUnit tests
```

## Build

You need JDK 17, the Android SDK with platform 37.2, and a device or emulator on Android 8.0 (API 26) or later. A recent Android Studio provides these.

```sh
./gradlew test            # unit tests
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug    # install on a connected device
```

If you build from the command line, set `ANDROID_HOME` or add `sdk.dir=...` to `local.properties`.

## Download the APK from GitHub Actions

1. Open the repository's **Actions** tab and pick the latest successful **Android CI** run.
2. Under **Artifacts**, download `talking-milo-debug-apk` (sign-in required).
3. Unzip it and install `app-debug.apk`, allowing installs from unknown sources.

## Test on a real phone

Emulators do not represent microphone behavior well. Check:

- talk-back starts promptly and the voice threshold suits your room;
- Milo does not hear and repeat his own voice or effects;
- the mouth stays in step with playback, including over Bluetooth;
- the mic indicator disappears when you leave the app;
- an incoming call interrupts playback without a crash.
