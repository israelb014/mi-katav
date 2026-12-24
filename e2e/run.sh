#!/usr/bin/env bash
# Emulator E2E: posts fake WhatsApp / other-app notifications and prints what Mi Katav announced.
# Needs: debug app + poster-wa + poster-other installed, listener allowed, onboarding done.
set -u
A="timeout 20 adb"
post(){ local pkg=$1; shift; $A shell am start -n "$pkg/e2e.poster.Post" "$@" >/dev/null; sleep "${GAP:-4}"; }
$A logcat -c
W=com.whatsapp
post $W --es type msg --es name "'דנה כהן'" --es id dana
post $W --es type msg --es name "'דנה כהן'" --es id dana --es text "'שוב'"
post $W --es type group --es name "'אמא'" --es group "'משפחה'" --es id fam
post $W --es type self --es name "'יוסי'" --es id yossi
post $W --es type msg --es name "'+972 52-123-4567'" --es id unknown
post $W --es type summary --es text "'5 messages from 3 chats'" --es id sum
post $W --es type call --es name "'דנה כהן'" --es id call1
post $W --es type outcall --es name "'יוסי'" --es id call2
GAP=1 post $W --es type msg --es name "'רון'" --es id ron --es text a
GAP=1 post $W --es type msg --es name "'רון'" --es id ron --es text b
GAP=4 post $W --es type msg --es name "'רון'" --es id ron --es text c
post e2e.other.shop --es type other --es name "'החבילה שלך בדרך'" --es id o1
$A logcat -d -s MiKatav:I | grep -E "SPEAK|SKIP"

# ---- 1.1.0: other apps (Poster = e2e.other.shop) say the app name; noise is filtered ----
$A logcat -c
O=e2e.other.shop
post $O --es type other --es name "'שלום'" --es id n1                        # -> spoken name
post $O --es type low --es name "'נמוך'" --es id n2                          # LOW importance -> nothing (the manifest filter "alerting" already drops it)
post $O --es type silent --es name "'שקט'" --es id n3                        # setSilent -> nothing
post $O --es type progress --es name "'הורדה'" --es id n4                    # progress -> nothing
post $O --es type media --es name "'שיר'" --es id n5                         # media -> nothing
post $O --es type same --es name "'א'" --es id n6                            # -> spoken name
post $O --es type same --es name "'ב'" --es id n6                            # update, same when -> nothing
GAP=1 post $O --es type other --es name "'1'" --es id b1                     # -> spoken name
GAP=1 post $O --es type other --es name "'2'" --es id b2                     # same app <3s -> nothing
GAP=4 post $O --es type other --es name "'3'" --es id b3                     # same app <3s -> nothing
echo "---- other apps:"
$A logcat -d -s MiKatav:I | grep -E "SPEAK|SKIP"

# ---- 1.2.0: glasses reminder. The debug-only DebugDriveReceiver fakes Play services' transition intent. ----
# Clears the 30-minute gate first, so the first drive reminds and the rest are blocked.
$A shell am force-stop com.ibfix.mikatav
$A shell "run-as com.ibfix.mikatav sed -i /last_reminder/d shared_prefs/mikatav.xml"
$A shell cmd notification allow_listener com.ibfix.mikatav/com.ibfix.mikatav.service.NotifListener; sleep 4
$A logcat -c
D="$A shell am broadcast -f 0x20 -n com.ibfix.mikatav/.glasses.DebugDriveReceiver"
$D --es kind enter >/dev/null; sleep 2                    # -> SPEAK ישראל, שים משקפיים
$D --es kind enter --ei count 2 >/dev/null; sleep 2       # within 30 min -> nothing
$D --es kind exit >/dev/null; $D --es kind walk >/dev/null; sleep 2   # not a drive start -> nothing
echo "---- glasses:"
$A logcat -d -s MiKatav:I | grep -E "SPEAK|SKIP|GLASSES"

# ---- 1.3.0: control events (logged only) and an intent without a result ----
$A logcat -c
$D --es kind still >/dev/null; $D --es kind walk >/dev/null; $D --es kind exit >/dev/null; $D --es kind noresult >/dev/null; sleep 2
echo "---- control events (no SPEAK expected):"
$A logcat -d -s MiKatav:I | grep -E "SPEAK|SKIP|GLASSES"

# ---- 1.3.0: registration refresh from an incoming notification (6 hours / retry after failure, once a minute) ----
$A logcat -c
O=e2e.other.shop
$D --es kind regage --el ago_ms 60000 >/dev/null;              post $O --es type other --es name "'r1'" --es id r1   # 1 min old, after boot -> no registration
$D --es kind regage --el ago_ms 21700000 >/dev/null;           post $O --es type other --es name "'r2'" --es id r2   # >6h old -> registered (NOTIFICATION)
$D --es kind regage --el ago_ms 1000 --ez fail true >/dev/null;  post $O --es type other --es name "'r3'" --es id r3 # failed 1s ago -> no retry yet
$D --es kind regage --el ago_ms 61000 --ez fail true >/dev/null; post $O --es type other --es name "'r4'" --es id r4 # failed 61s ago -> registered (NOTIFICATION)
echo "---- registration from notifications (expect exactly 2 NOTIFICATION registrations):"
$A logcat -d -s MiKatav:I | grep -E "GLASSES registered|GLASSES register failed"
