package com.ibfix.mikatav.ui.screens

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import com.ibfix.mikatav.core.SpokenNames
import com.ibfix.mikatav.speech.Speaker
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.ibfix.mikatav.BuildConfig
import com.ibfix.mikatav.core.AppMode
import com.ibfix.mikatav.core.Packages
import com.ibfix.mikatav.data.AppEntry
import com.ibfix.mikatav.data.Store
import com.ibfix.mikatav.service.NotifListener
import com.ibfix.mikatav.ui.AppState
import com.ibfix.mikatav.ui.Screen
import com.ibfix.mikatav.ui.components.IconBadge
import com.ibfix.mikatav.ui.components.MkCard
import com.ibfix.mikatav.ui.components.MkToggle
import com.ibfix.mikatav.ui.components.SecondaryButton
import com.ibfix.mikatav.ui.components.SectionLabel
import com.ibfix.mikatav.ui.components.Segmented
import com.ibfix.mikatav.ui.components.pressable
import com.ibfix.mikatav.ui.icons.MkIcons
import com.ibfix.mikatav.ui.theme.Mk
import com.ibfix.mikatav.ui.theme.Type
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: AppState) {
    val master by Store.master.collectAsState()
    val headphones by Store.headphonesOnly.collectAsState()
    val rate by Store.rate.collectAsState()
    val apps by Store.apps.collectAsState()
    val ctx = LocalContext.current
    val gmailInstalled = remember {
        runCatching { ctx.packageManager.getPackageInfo(Packages.GMAIL, 0); true }.getOrDefault(false)
    }
    // Gmail is listed even before its first notification, so its modes (incl. sender + subject) are reachable.
    val others = apps.filter { !Packages.isSpecial(it.pkg) }.let { l ->
        if (gmailInstalled && l.none { it.pkg == Packages.GMAIL }) (l + AppEntry(Packages.GMAIL, "Gmail", AppMode.NAME, 0)).sortedBy { it.label.lowercase() }
        else l
    }
    val list = rememberLazyListState()
    val appsIndex = 7

    LaunchedEffect(state.scrollTarget) {
        val t = state.scrollTarget ?: return@LaunchedEffect
        val i = others.indexOfFirst { it.pkg == t }
        // Items before the app rows: header..apps label = 8 (0..7).
        list.animateScrollToItem(if (i >= 0) appsIndex + 1 + i else appsIndex)
        state.scrollTarget = null
    }

    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().imePadding(),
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
                Text("הגדרות", style = Type.Display)
            }
        }
        item { SectionLabel("כללי") }
        item {
            MkCard {
                SwitchRow(MkIcons.Power, Mk.Violet, "הקראה פעילה", "מתג ראשי לכל ההקראות", master, Store::setMaster)
                Divider()
                SwitchRow(MkIcons.Headphones, Mk.Mint, "רק כשאוזניות מחוברות", "חוטיות, Bluetooth או USB", headphones, Store::setHeadphonesOnly)
            }
        }
        item { SectionLabel("דיבור") }
        item {
            var local by remember(rate) { mutableFloatStateOf(rate) }
            MkCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(MkIcons.Wave, Mk.Violet)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("מהירות דיבור", style = Type.CardTitle)
                        Text(String.format(Locale.US, "×%.1f", local), style = Type.Small)
                    }
                    SecondaryButton("בדיקה", icon = MkIcons.Speaker, tint = Mk.Violet, onClick = state::test)
                }
                Spacer(Modifier.height(10.dp))
                Slider(
                    value = local, onValueChange = { local = it }, onValueChangeFinished = { Store.setRate(local) },
                    valueRange = 0.5f..2.0f, steps = 14,
                    colors = SliderDefaults.colors(
                        thumbColor = Mk.Text, activeTrackColor = Mk.Violet, inactiveTrackColor = Mk.SurfaceHigh,
                        activeTickColor = Mk.Violet.copy(alpha = 0f), inactiveTickColor = Mk.Text.copy(alpha = 0f),
                    ),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("איטי", style = Type.Label)
                    Text("מהיר", style = Type.Label)
                }
            }
        }
        item { SectionLabel("גרסה") }
        item {
            MkCard(onClick = state::openDownloadPage) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(MkIcons.External, Mk.Mint)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("בדיקת עדכון", style = Type.CardTitle)
                        Text("גרסה ${BuildConfig.VERSION_NAME}", style = Type.Small)
                    }
                    Icon(MkIcons.Chevron, null, tint = Mk.TextFaint, modifier = Modifier.size(22.dp))
                }
            }
        }
        item {
            Column {
                SectionLabel("אפליקציות אחרות")
                Text(
                    "כל אפליקציה ששלחה התראה מאז ההתקנה. ברירת המחדל: אומרים את שם האפליקציה. אפשר לשנות איך השם נשמע.",
                    style = Type.Small, modifier = Modifier.padding(start = 6.dp, top = 2.dp, bottom = 4.dp),
                )
            }
        }
        if (others.isEmpty()) {
            item {
                MkCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(MkIcons.Grid, Mk.TextDim)
                        Spacer(Modifier.width(14.dp))
                        Text("עוד לא הגיעו התראות מאפליקציות אחרות", style = Type.Body, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        items(others, key = { it.pkg }) { AppRow(it) }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, tint: androidx.compose.ui.graphics.Color, title: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.CardTitle)
            Text(sub, style = Type.Small)
        }
        MkToggle(on, set)
    }
}

@Composable
private fun Divider() {
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(1.dp).background(Mk.Stroke))
}

private val baseModes = listOf(AppMode.SILENT, AppMode.NAME, AppMode.NAME_TITLE)
private val gmailModes = baseModes + AppMode.SENDER_SUBJECT

private fun modeLabel(m: AppMode) = when (m) {
    AppMode.SILENT -> "שקט"
    AppMode.NAME -> "שם"
    AppMode.NAME_TITLE -> "שם + כותרת"
    AppMode.SENDER_SUBJECT -> "שולח + נושא"
}

private fun modeHint(m: AppMode) = when (m) {
    AppMode.SILENT -> "לא מקריא כלום"
    AppMode.NAME -> "אומר רק את שם האפליקציה"
    AppMode.NAME_TITLE -> "אומר את שם האפליקציה ואת כותרת ההתראה"
    AppMode.SENDER_SUBJECT -> "אומר מי שלח את המייל ומה הנושא"
}

@Composable
private fun AppRow(app: AppEntry) {
    val ctx = LocalContext.current
    val icon = remember(app.pkg) { loadIcon(ctx, app.pkg) }
    val modes = if (app.pkg == Packages.GMAIL) gmailModes else baseModes
    // Local text so clearing the field doesn't snap back to the default while typing.
    var spoken by remember(app.pkg) { mutableStateOf(app.spokenName) }
    MkCard(padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Image(icon, null, Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)))
            else IconBadge(MkIcons.Grid, Mk.TextDim, 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, style = Type.CardTitle, maxLines = 1)
                Text(app.pkg, style = Type.Label, maxLines = 1)
            }
            if (app.mode != AppMode.SILENT) Icon(MkIcons.Speaker, null, tint = Mk.Violet, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("שם להקראה", style = Type.Label, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = spoken,
                onValueChange = { v -> spoken = v; Store.setSpokenName(app.pkg, v, app.label) },
                singleLine = true,
                textStyle = Type.Body.copy(color = Mk.Text),
                cursorBrush = SolidColor(Mk.Violet),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier.weight(1f).height(50.dp)
                    .clip(Mk.Shape).background(Mk.Bg.copy(alpha = 0.6f)).border(1.dp, Mk.Stroke, Mk.Shape),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize().padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                        if (spoken.isEmpty()) Text(SpokenNames.default(app.label, app.pkg), style = Type.Body.copy(color = Mk.TextFaint))
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(10.dp))
            SecondaryButton("השמע", icon = MkIcons.Speaker, tint = Mk.Violet) {
                Speaker.speak(spoken.trim().ifEmpty { SpokenNames.default(app.label, app.pkg) })
            }
        }
        Spacer(Modifier.height(12.dp))
        Segmented(modes.map(::modeLabel), modes.indexOf(app.mode).coerceAtLeast(0)) { Store.setMode(app.pkg, modes[it], app.label) }
        Spacer(Modifier.height(8.dp))
        Text(modeHint(app.mode), style = Type.Small.copy(color = Mk.TextFaint), modifier = Modifier.padding(start = 6.dp))
    }
}

private fun loadIcon(ctx: Context, pkg: String): ImageBitmap? {
    runCatching { return ctx.packageManager.getApplicationIcon(pkg).toBitmap(144, 144).asImageBitmap() }
    val f = NotifListener.iconFile(ctx, pkg)
    return if (f.exists()) runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() else null
}

