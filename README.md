# מי כתב

Android app that announces incoming notifications out loud in Hebrew: the sender's name for WhatsApp, "קבוצה" for groups, "שיחה מ…" for incoming calls. Every other app (Gmail included) says its Hebrew spoken name by default (Claude → "קלוד"). Per app: silent / name / name + title, plus sender + subject for Gmail, and an editable spoken name with a preview button. Noise (ongoing, low-importance, silent, media, progress, system UI, updates, bursts within 3 s) is never spoken.

- Download page: https://israelb014.github.io/mi-katav/
- Glasses reminder: when Activity Recognition (Play services Transition API, IN_VEHICLE ENTER) reports a car drive starting, it says "ישראל, שים משקפיים" and posts a notification with the same text. At most once per 30 minutes. No location, GPS or Bluetooth.
- Everything stays on the phone. Permissions: battery-optimization exemption, physical activity (drive start), notifications (the glasses notification). No internet, no location, no contacts, no phone state.
- Kotlin, Jetpack Compose, Material 3, minSdk 26, targetSdk 37.

## Build
Every push to `main` runs `.github/workflows/release.yml`. It computes the next version from the last `v*` tag, runs the unit tests, builds a signed release APK, publishes a GitHub Release, and updates the Pages download page.

Local: `. ./env.sh && ./gradlew :app:testDebugUnitTest :app:assembleDebug`

## Emulator E2E
`e2e/poster` is a test-only app built in flavors that use the real package names (`com.whatsapp`, …). It posts fake notifications. `e2e/run.sh` posts a scripted sequence and prints what the app announced (debug builds log `MiKatav: SPEAK …`). It ends by faking drive starts through the debug-only `DebugDriveReceiver`, which builds the same intent Play services sends.

Font: Heebo (SIL OFL, see FONT-LICENSE.txt).
