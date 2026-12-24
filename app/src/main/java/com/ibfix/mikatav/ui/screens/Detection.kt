package com.ibfix.mikatav.ui.screens

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import android.os.Build
import com.ibfix.mikatav.BuildConfig
import com.ibfix.mikatav.core.Detection
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.glasses.Glasses
import com.ibfix.mikatav.ui.AppState
import com.ibfix.mikatav.ui.Screen
import com.ibfix.mikatav.ui.components.MkCard
import com.ibfix.mikatav.ui.components.PulseDot
import com.ibfix.mikatav.ui.components.SecondaryButton
import com.ibfix.mikatav.ui.components.SectionLabel
import com.ibfix.mikatav.ui.components.pressable
import com.ibfix.mikatav.ui.icons.MkIcons
import com.ibfix.mikatav.ui.theme.Mk
import com.ibfix.mikatav.ui.theme.Type

/** "פרטי זיהוי": registration state and the last 50 received events. Stored only on the phone. */
@Composable
fun DetectionScreen(state: AppState) {
    val ctx = LocalContext.current
    val on by Store.glasses.collectAsState()
    val reg by Store.reg.collectAsState()
    val log by Store.driveLog.collectAsState()
    val lastDrive by Store.lastDrive.collectAsState()
    val connected by Store.serviceConnected.collectAsState()
    val gms = remember { Glasses.gmsVersion(ctx) }
    val boot = Glasses.bootTime()
    val st = Detection.status(on, Manifest.permission.ACTIVITY_RECOGNITION !in state.glassesMissing, reg, System.currentTimeMillis(), boot)

    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = top + 12.dp, bottom = bottom + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).pressable { state.screen = Screen.HOME }
                        .clip(Mk.Shape).background(Mk.Surface).border(1.dp, Mk.Stroke, Mk.Shape),
                    contentAlignment = Alignment.Center,
                ) { Icon(MkIcons.Back, "חזרה", tint = Mk.Text, modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width(14.dp))
                Text("פרטי זיהוי", style = Type.Display)
            }
        }
        item {
            MkCard(highlight = if (st.registered) null else if (on) Mk.Danger else null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PulseDot(if (st.registered) Mk.Mint else if (on) Mk.Danger else Mk.TextFaint, st.registered)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (st.registered) "רשום לזיהוי" else "לא רשום לזיהוי", style = Type.CardTitle)
                        st.reason?.let { Text(it, style = Type.Small) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Kv("רישום אחרון", Glasses.time(reg.lastAttempt))
                Kv("הופעל על ידי", Glasses.triggerLabel(reg.trigger))
                Kv("תוצאה", when {
                    reg.lastFailed -> "נכשל: ${reg.error}"
                    reg.lastSuccess > 0 && reg.lastSuccess >= reg.lastAttempt -> "הצליח"
                    reg.lastAttempt > 0 && !on -> "בוטל"
                    reg.lastAttempt > 0 -> "ממתין לתשובה"
                    else -> "-"
                })
                Kv("רישום מוצלח אחרון", Glasses.time(reg.lastSuccess))
                Kv("הפעלת הטלפון", Glasses.time(boot))
                Kv("נסיעה אחרונה", Glasses.time(lastDrive))
            }
        }
        item {
            MkCard {
                Kv("גרסת האפליקציה", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", ltr = true)
                Kv("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", ltr = true)
                Kv("Google Play Services", gms, ltr = true)
                Kv("שירות ההתראות", if (connected) "מחובר" else "לא מחובר")
                Kv("סוללה ללא הגבלה", if (state.batteryIgnored) "כן" else "לא")
                Spacer(Modifier.height(12.dp))
                SecondaryButton("העתק פרטים", Modifier.fillMaxWidth(), icon = MkIcons.Copy, tint = Mk.Violet, onClick = state::copyDetails)
            }
        }
        item { SectionLabel("אירועים אחרונים (${log.size} מתוך ${Detection.LOG_CAP})") }
        if (log.isEmpty()) item {
            MkCard { Text("עוד לא הגיע שום אירוע מ-Google Play Services", style = Type.Small) }
        }
        items(log) { e ->
            MkCard(padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // RTL paragraphs, so an English event name still sits on the right, away from the time.
                    Text(e.what, style = Type.Small.copy(color = Mk.Text, textDirection = TextDirection.Rtl), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Text(Glasses.time(e.at), style = Type.Small.copy(textDirection = TextDirection.Ltr))
                }
                Text(e.result, style = Type.Small.copy(textDirection = TextDirection.Rtl))
                if (e.eventAt > 0 && e.at - e.eventAt >= 1_000) Text("קרה ב-${Glasses.time(e.eventAt)}", style = Type.Small)
            }
        }
    }
}

@Composable
private fun Kv(k: String, v: String, ltr: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        // The label never wraps; a long value (e.g. the Play services version) wraps instead.
        Text(k, style = Type.Small, maxLines = 1, softWrap = false)
        Spacer(Modifier.width(16.dp))
        Text(
            v, style = Type.Small.copy(color = Mk.Text, textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content, textAlign = TextAlign.Left),
            modifier = Modifier.weight(1f),
        )
    }
}
