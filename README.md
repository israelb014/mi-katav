# מי כתב

Android app that announces incoming notifications out loud in Hebrew: the sender's name for WhatsApp, "קבוצה" for groups, "שיחה מ…" for incoming calls. Every other app (Gmail included) says its Hebrew spoken name by default (Claude → "קלוד"). Per app: silent / name / name + title, plus sender + subject for Gmail, and an editable spoken name with a preview button. Noise (ongoing, low-importance, silent, media, progress, system UI, updates, bursts within 3 s) is never spoken.

- Download page: https://israelb014.github.io/mi-katav/
- Glasses reminder: when Activity Recognition (Play services Transition API, IN_VEHICLE ENTER) reports a car drive starting, it says "ישראל, שים משקפיים" and posts a notification with the same text. At most once per 30 minutes. No location, GPS or Bluetooth.
  - Battery: only the Transition API. No activity polling, alarms, wake locks or services of its own.
  - Registration (one explicit mutable PendingIntent, so re-registering replaces it and never duplicates): every app open, listener connect (also after boot), app update, switch on, permission grant, and on any incoming notification when the last success is 6+ hours old, from before the last boot, or failed (then at most once a minute). Switch off unregisters.
  - The same request also subscribes to control events (IN_VEHICLE EXIT, WALKING ENTER, STILL ENTER). They are only logged; only IN_VEHICLE ENTER reminds and updates the last drive time.
  - The card shows "רשום לזיהוי" / "לא רשום לזיהוי" and the reason. "פרטי זיהוי" shows the last registration (time, trigger, result) and the last 50 received events, including intents that arrived without a result. "העתק פרטים" copies it with the app, Android and Play services versions. All of it stays on the phone.
- Everything stays on the phone. Permissions: battery-optimization exemption, physical activity (drive start), notifications (the glasses notification). No internet, no location, no contacts, no phone state.
- Kotlin, Jetpack Compose, Material 3, minSdk 26, targetSdk 37.

## Build
Every push to `main` runs `.github/workflows/release.yml`. It computes the next version from the last `v*` tag, runs the unit tests, builds a signed release APK, publishes a GitHub Release, and updates the Pages download page.

Local: `. ./env.sh && ./gradlew :app:testDebugUnitTest :app:assembleDebug`

## Emulator E2E
`e2e/poster` is a test-only app built in flavors that use the real package names (`com.whatsapp`, …). It posts fake notifications. `e2e/run.sh` posts a scripted sequence and prints what the app announced (debug builds log `MiKatav: SPEAK …`). It ends by faking drive starts and control events through the debug-only `DebugDriveReceiver`, which builds the same intent Play services sends, and by backdating the registration state to check the 6-hour refresh and the retry after a failure.

Font: Heebo (SIL OFL, see FONT-LICENSE.txt).
