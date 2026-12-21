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
