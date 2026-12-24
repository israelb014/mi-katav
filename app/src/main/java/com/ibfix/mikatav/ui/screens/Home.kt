package com.ibfix.mikatav.ui.screens

import android.Manifest
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ibfix.mikatav.core.AppMode
import com.ibfix.mikatav.core.Detection
import com.ibfix.mikatav.core.DriveReminder
import com.ibfix.mikatav.core.Packages
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.glasses.Glasses
import com.ibfix.mikatav.speech.Speaker
import com.ibfix.mikatav.speech.VoiceState
import com.ibfix.mikatav.ui.AppState
import com.ibfix.mikatav.ui.Screen
import com.ibfix.mikatav.ui.components.IconBadge
import com.ibfix.mikatav.ui.components.MkCard
import com.ibfix.mikatav.ui.components.MkToggle
import com.ibfix.mikatav.ui.components.ProgressRing
import com.ibfix.mikatav.ui.components.PulseDot
import com.ibfix.mikatav.ui.components.SecondaryButton
import com.ibfix.mikatav.ui.components.pressable
import com.ibfix.mikatav.ui.icons.MkIcons
import com.ibfix.mikatav.ui.theme.Mk
import com.ibfix.mikatav.ui.theme.Type
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(state: AppState) {
    val master by Store.master.collectAsState()
    val wa by Store.whatsapp.collectAsState()
    val today by Store.today.collectAsState()
    val apps by Store.apps.collectAsState()
    val connected by Store.serviceConnected.collectAsState()
    val voice by Speaker.state.collectAsState()
    val active = state.listenerGranted && connected
    val dim by animateFloatAsState(if (master) 1f else 0.45f, label = "dim")

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(MkIcons.Logo, null, tint = Mk.Violet, modifier = Modifier.size(38.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("מי כתב", style = Type.Display)
                Text("מקריאה לך מי כתב, בקול", style = Type.Small)
            }
            Box(
                Modifier.size(52.dp).pressable { state.scrollTarget = null; state.screen = Screen.SETTINGS }
                    .clip(Mk.Shape).background(Mk.Surface).border(1.dp, Mk.Stroke, Mk.Shape),
                contentAlignment = Alignment.Center,
            ) { Icon(MkIcons.Sliders, "הגדרות", tint = Mk.Text, modifier = Modifier.size(24.dp)) }
        }

        AnimatedVisibility(voice == VoiceState.NO_ENGINE || voice == VoiceState.NO_HEBREW, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            MkCard(highlight = Mk.Amber) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(MkIcons.Alert, Mk.Amber)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (voice == VoiceState.NO_ENGINE) "חסר מנוע הדיבור של Google" else "חסר קול עברי", style = Type.CardTitle)
                        Text(if (voice == VoiceState.NO_ENGINE) "בלעדיו אין הקראה בעברית" else "צריך להוריד את הקול לטלפון", style = Type.Small)
                    }
                }
                Spacer(Modifier.height(14.dp))
                SecondaryButton(if (voice == VoiceState.NO_ENGINE) "התקנה מחנות Play" else "הורדת הקול העברי", Modifier.fillMaxWidth(), icon = MkIcons.External, tint = Mk.Amber, onClick = state::fixVoice)
            }
        }

        // Service status
        MkCard(highlight = if (active) null else Mk.Danger) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulseDot(if (active) Mk.Mint else Mk.Danger, active)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (active) "השירות פעיל" else "השירות לא פעיל", style = Type.CardTitle)
                    Text(
                        when {
                            !state.listenerGranted -> "אין גישה להתראות"
                            !connected -> "המערכת עצרה את השירות"
                            !state.batteryIgnored -> "פעיל, אבל חיסכון הסוללה עלול לעצור אותו"
                            else -> "מאזין להתראות חדשות"
                        },
                        style = Type.Small,
                    )
                }
                if (!active) SecondaryButton("תיקון", tint = Mk.Danger, onClick = state::fixService)
                else if (!state.batteryIgnored) SecondaryButton("תיקון", tint = Mk.Amber, onClick = state::requestBattery)
            }
        }

        // Hero ring
        MkCard(Modifier.alpha(dim), padding = 24.dp) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ProgressRing(today) }
        }

        // Master toggle
        MkCard(highlight = if (master) Mk.Violet else null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(MkIcons.Power, if (master) Mk.Violet else Mk.TextDim)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (master) "הקראה פעילה" else "הקראה כבויה", style = Type.CardTitle)
                    Text(if (master) "ההתראות יוקראו בקול" else "שום דבר לא יוקרא", style = Type.Small)
                }
                MkToggle(master, Store::setMaster)
            }
        }

        Column(Modifier.alpha(dim), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ToggleCard(MkIcons.Chat, Mk.WaGreen, "WhatsApp", "שם השולח, ״קבוצה״, ושיחות נכנסות", wa, Store::setWhatsapp, master)
            val gmail = apps.firstOrNull { it.pkg == Packages.GMAIL }
            val gmMode = gmail?.mode ?: AppMode.NAME
            ToggleCard(
                MkIcons.Mail, Mk.MailRed, "Gmail", modeSummary(gmMode, gmail?.spokenName ?: "ג'ימייל"), gmMode != AppMode.SILENT,
                { on -> Store.setMode(Packages.GMAIL, if (on) AppMode.NAME else AppMode.SILENT, "Gmail") }, master,
                onClick = { state.scrollTarget = Packages.GMAIL; state.screen = Screen.SETTINGS },
            )

            val others = apps.filter { !Packages.isSpecial(it.pkg) && it.pkg != Packages.GMAIL }
            val loud = others.count { it.mode != AppMode.SILENT }
            MkCard(onClick = { state.scrollTarget = "apps"; state.screen = Screen.SETTINGS }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(MkIcons.Grid, Mk.Indigo)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("אפליקציות אחרות", style = Type.CardTitle)
                        Text(
                            when {
                                others.isEmpty() -> "יופיעו כאן אחרי ההתראה הראשונה"
                                others.size == 1 -> if (loud == 1) "אפליקציה אחת, מוקראת" else "אפליקציה אחת, בשקט"
                                loud == others.size -> "${others.size} אפליקציות, כולן מוקראות"
                                loud == 0 -> "${others.size} אפליקציות, כולן בשקט"
                                else -> "$loud מוקראות מתוך ${others.size}"
                            },
                            style = Type.Small,
                        )
                    }
                    Icon(MkIcons.Chevron, null, tint = Mk.TextFaint, modifier = Modifier.size(22.dp))
                }
            }
        }
        GlassesCard(state)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun GlassesCard(state: AppState) {
    val on by Store.glasses.collectAsState()
    val lastDrive by Store.lastDrive.collectAsState()
    val reg by Store.reg.collectAsState()
    val st = Detection.status(on, Manifest.permission.ACTIVITY_RECOGNITION !in state.glassesMissing, reg, System.currentTimeMillis(), Glasses.bootTime())
    var askedAt by remember { mutableLongStateOf(0L) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        state.refreshGlasses()
        // Answered with no dialog shown = the system will not ask again; the switch is in app settings.
        if (res.values.any { !it } && SystemClock.elapsedRealtime() - askedAt < 400) state.openAppDetails()
    }
    val needsOk = on && (state.glassesMissing.isNotEmpty() || state.notificationsOff)

    MkCard(highlight = if (needsOk) Mk.Amber else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(MkIcons.Glasses, if (on) Mk.Mint else Mk.TextDim)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("תזכורת משקפיים", style = Type.CardTitle)
                Text(if (on) "בתחילת נסיעה: ״${DriveReminder.TEXT}״" else "כבויה", style = Type.Small)
            }
            MkToggle(on, state::setGlasses)
        }
        // Registration status; opens the detection details.
        Row(
            Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Mk.SurfaceHigh)
                .pressable { state.screen = Screen.DETECTION }.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulseDot(if (st.registered) Mk.Mint else if (on) Mk.Danger else Mk.TextFaint, st.registered)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(if (st.registered) "רשום לזיהוי" else "לא רשום לזיהוי", style = Type.Small.copy(color = Mk.Text))
                st.reason?.let { Text(it, style = Type.Small) }
            }
            Text("פרטי זיהוי", style = Type.Small)
            Icon(MkIcons.Chevron, null, tint = Mk.TextFaint, modifier = Modifier.size(20.dp))
        }
        AnimatedVisibility(needsOk, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (Manifest.permission.ACTIVITY_RECOGNITION in state.glassesMissing) "צריך אישור לזיהוי נסיעה" else "צריך אישור להתראות",
                    style = Type.Small, modifier = Modifier.weight(1f),
                )
                SecondaryButton("אישור", tint = Mk.Amber) {
                    val missing = state.glassesMissing
                    if (missing.isNotEmpty()) { askedAt = SystemClock.elapsedRealtime(); ask.launch(missing.toTypedArray()) }
                    else state.openNotificationSettings()
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(lastDriveText(lastDrive), style = Type.Small, modifier = Modifier.weight(1f))
            SecondaryButton("נסה עכשיו", icon = MkIcons.Speaker, tint = Mk.Mint, onClick = state::tryGlasses)
        }
    }
}

private fun lastDriveText(t: Long): String {
    if (t <= 0) return "עוד לא זוהתה נסיעה"
    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(t).atZone(zone)
    val today = LocalDate.now(zone)
    val time = dt.format(DateTimeFormatter.ofPattern("HH:mm"))
    val day = when (dt.toLocalDate()) {
        today -> "היום"
        today.minusDays(1) -> "אתמול"
        else -> dt.format(DateTimeFormatter.ofPattern("d.M"))
    }
    return "נסיעה אחרונה: $day, $time"
}

@Composable
private fun ToggleCard(
    icon: ImageVector, tint: Color, title: String, sub: String, on: Boolean, set: (Boolean) -> Unit, enabled: Boolean,
    onClick: (() -> Unit)? = null,
) {
    MkCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.CardTitle)
                Text(sub, style = Type.Small)
            }
            MkToggle(on, set, enabled = enabled)
        }
    }
}


fun modeSummary(m: AppMode, name: String): String = when (m) {
    AppMode.SILENT -> "שקט"
    AppMode.NAME -> "אומר ״$name״"
    AppMode.NAME_TITLE -> "אומר ״$name״ ואת הכותרת"
    AppMode.SENDER_SUBJECT -> "מי שלח ומה הנושא"
}
