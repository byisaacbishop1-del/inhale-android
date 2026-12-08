# F-Droid hand-off

Package: `org.inhaleproject.breathwork` · version name: `1.0` · version code: `3`
Minimum Android: 8.0 (API 26) · licence: `GPL-3.0-or-later`.

This project targets the **main F-Droid repository's standard signing route**.
The unsigned APK is a build artifact, not the file to distribute directly.
F-Droid builds from the tagged source and signs the resulting APK itself. Do not use
the previous debug key or any credentials for this route.

The prototype used `com.inhale.app`, which is already in use by an unrelated app.
This release uses `org.inhaleproject.breathwork`. Keep that ID stable once published.
The two builds install separately; debug preferences do not carry over.

## Before requesting inclusion

1. Publish the source in a public upstream repository you control, confirm that all
   included materials may be redistributed, and tag the exact commit you want built.
   Keep the app-code licence and the separate font licence in the source.
2. Check [F-Droid's inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/).
   The main repo normally expects at least three months of active public development
   unless an exception applies. Check eligibility before requesting a listing.
3. Run the release checks from the project root with OpenJDK 17, Gradle 8.7, and
   Android SDK Platform 34. Use the Gradle wrapper or the same Gradle version:

   ```sh
   ./gradlew --no-daemon testReleaseUnitTest lintRelease assembleRelease
   ```
4. Use the [submission guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/).
   The build recipe should target module `app` and use the release Gradle build
   (`subdir: app`, `gradle: [yes]`). Use the actual public repository URL and tagged
   revision. The listing copy and version-code changelog live in `fastlane/metadata`.
   Include genuine screenshots after taking them on a device; do not reuse the
   earlier web prototype. Check launch, wheel selection, pause and resume, and
   sound and haptics on a phone before distributing.

No store account, Google Play signing, or upload is required to build this version.
