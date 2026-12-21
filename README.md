# מי כתב

Android app that announces incoming notifications out loud in Hebrew: the sender's name for WhatsApp, "קבוצה" for groups, "שיחה מ…" for incoming calls, and the sender and subject for Gmail. Other apps are silent by default, and each one can be set per app.

- Download page: https://israelb014.github.io/mi-katav/
- Everything stays on the phone. The only permission is the battery-optimization exemption. No internet, no contacts, no phone state.
- Kotlin, Jetpack Compose, Material 3, minSdk 26, targetSdk 37.

## Build
Every push to `main` runs `.github/workflows/release.yml`. It computes the next version from the last `v*` tag, runs the unit tests, builds a signed release APK, publishes a GitHub Release, and updates the Pages download page.

Local: `. ./env.sh && ./gradlew :app:testDebugUnitTest :app:assembleDebug`

## Emulator E2E
`e2e/poster` is a test-only app built in flavors that use the real package names (`com.whatsapp`, …). It posts fake notifications. `e2e/run.sh` posts a scripted sequence and prints what the app announced (debug builds log `MiKatav: SPEAK …`).

Font: Heebo (SIL OFL, see FONT-LICENSE.txt).
