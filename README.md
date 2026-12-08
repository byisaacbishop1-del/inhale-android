[![INHALE’s practice wheel and active breathing session, captured on an Android emulator](https://github.com/byisaacbishop1-del/inhale-android/releases/download/v1.0/INHALE-cover.png)](https://github.com/byisaacbishop1-del/inhale-android/releases/tag/v1.0)

<p align="center">
  <a href="#what-you-get">What you get</a> ·
  <a href="#build-from-source">Build from source</a> ·
  <a href="docs/f-droid.md">F-Droid</a> ·
  <a href="LICENSE">Licence</a>
</p>

# INHALE.

**A breathing app that asks nothing of you.** Pick a practice, follow the dots, and get back to your day. No account, ads, tracking or paywall.

**Android 8.0+** · **Native Kotlin + Compose** · **Fully offline** · **GPL-3.0-or-later**

## Install on Android

**[Download INHALE 1.0 (.apk)](https://github.com/byisaacbishop1-del/inhale-android/releases/download/v1.0/INHALE-1.0-signed.apk)** · [Release notes and checksum](https://github.com/byisaacbishop1-del/inhale-android/releases/tag/v1.0)

Open the downloaded APK on your Android 8.0+ phone. If Android asks you to allow installs from your browser or Files app, you can turn that permission off again after installing. No GitHub account needed.

[Help test the first session](https://github.com/byisaacbishop1-del/inhale-android/issues/1)

## What you get

| | |
| --- | --- |
| **Find a breath** | Browse 68 practices on a colour-coded wheel. See the pattern, intensity and instructions before you start. |
| **Follow the dots** | The grid fills as you inhale and drains as you exhale. Sound and vibration are optional. Choose 1, 3 or 5 minutes, and tap the field to pause. |
| **Keep it yours** | Settings stay on your device. The app requests no internet permission and includes no analytics. |

The wheel has TalkBack actions, the player announces phase changes, and reduced-motion settings tone down decorative animation. Strong practices show a safety check before starting.

> **F-Droid status:** Not listed yet. This repo holds the source, listing copy and build instructions for the proposed release. The unsigned release produced by CI is intended for packaging, not direct installation.

## Build from source

Use JDK 17 and Android SDK Platform 34 with Build Tools 34.0.0. The Gradle wrapper pins Gradle 8.7 and verifies the distribution checksum.

```sh
./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
```

Output: `app/build/outputs/apk/release/app-release-unsigned.apk`. F-Droid’s main repository builds and signs from the publicly tagged source. See the [F-Droid hand-off](docs/f-droid.md).

## Inside the app

- `engine/`: breathing phases, elapsed-time session logic and cue decisions.
- `data/`: technique catalogue and categories.
- `ui/`: the Compose wheel, practice details and dot-based player.
- `audio/` and `haptics/`: local sound synthesis and Android vibration cues.
- `fastlane/`: proposed F-Droid listing copy and release notes.

The cover uses screenshots of INHALE 1.0 running on an Android emulator.

## Licence

The original INHALE. app code is licensed under **GPL-3.0-or-later**: you may
redistribute or modify it under GNU GPL version 3 or, at your option, any later
version. See [LICENSE](LICENSE).

Bundled Doto fonts are separately licensed under [SIL OFL 1.1](licenses/Doto-OFL.txt).
The included Gradle wrapper retains its upstream [Apache 2.0 licence](https://github.com/gradle/gradle/blob/v8.7.0/LICENSE).
