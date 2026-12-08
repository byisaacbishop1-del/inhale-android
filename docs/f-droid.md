# F-Droid packaging

INHALE is not on F-Droid yet. The [v1.0 source tag](https://github.com/byisaacbishop1-del/inhale-android/releases/tag/v1.0) was published on 8 December 2026. The main repo normally asks for three months of active public development unless an exception applies. See the [inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/#quality-control).

- App ID: `org.inhaleproject.breathwork`
- Version: `1.0` (code `3`)
- Minimum Android: 8.0 (API 26)
- Licence: `GPL-3.0-or-later`
- Build: Gradle module `app`, release variant
- Listing copy: [Fastlane metadata](../fastlane/metadata/android/en-US)

```sh
./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
```

The build produces an unsigned APK. F-Droid builds and signs its own copy from the tag. See the [packaging guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/).
