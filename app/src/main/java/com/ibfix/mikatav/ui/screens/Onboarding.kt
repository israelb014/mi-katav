package com.ibfix.mikatav.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ibfix.mikatav.speech.Speaker
import com.ibfix.mikatav.speech.VoiceState
import com.ibfix.mikatav.ui.AppState
import com.ibfix.mikatav.ui.components.MkCard
import com.ibfix.mikatav.ui.components.PrimaryButton
import com.ibfix.mikatav.ui.components.SecondaryButton
import com.ibfix.mikatav.ui.components.pressable
import com.ibfix.mikatav.ui.icons.MkIcons
import com.ibfix.mikatav.ui.theme.Mk
import com.ibfix.mikatav.ui.theme.Type

@Composable
fun OnboardingScreen(state: AppState) {
    val voice by Speaker.state.collectAsState()
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        StepBars(state.onboardingStep)
        AnimatedContent(
            targetState = state.onboardingStep,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                (slideInHorizontally(tween(420)) { -it / 3 } + fadeIn(tween(360))) togetherWith
                    (slideOutHorizontally(tween(420)) { it / 3 } + fadeOut(tween(200)))
            },
            label = "step",
        ) { step ->
            when (step) {
                0 -> Step(
                    icon = MkIcons.Bell, tint = Mk.Violet, n = 1,
                    title = "גישה להתראות",
                    body = "כדי לדעת מי כתב לך, האפליקציה צריכה הרשאה לקרוא התראות. הכל נשאר בטלפון, שום דבר לא נשלח לשום מקום.",
                    button = "פתיחת הגדרות ההתראות", onClick = state::requestListener,
                ) {
                    MkCard(highlight = Mk.Amber, padding = 18.dp) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(MkIcons.Alert, null, tint = Mk.Amber, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("המתג אפור או חסום?", style = Type.CardTitle.copy(fontSize = Type.Body.fontSize))
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "באפליקציה שהותקנה מקובץ, Android חוסם את ההרשאה עד שמאשרים. פתח את מידע על האפליקציה, לחץ על שלוש הנקודות למעלה ובחר ״אפשר הגדרות מוגבלות״. אחר כך חזור לכאן.",
                                    style = Type.Small,
                                )
                                Spacer(Modifier.height(12.dp))
                                SecondaryButton("מידע על האפליקציה", icon = MkIcons.External, tint = Mk.Amber, onClick = state::openAppDetails)
                            }
                        }
                    }
                }
                1 -> Step(
                    icon = MkIcons.Battery, tint = Mk.Mint, n = 2,
                    title = "פועל תמיד ברקע",
                    body = "כדי שהטלפון לא יעצור את השירות כדי לחסוך סוללה, אשר לאפליקציה לפעול בלי הגבלה. השירות כמעט לא צורך סוללה.",
                    button = "אישור פעולה ברקע", onClick = state::requestBattery,
                ) {
                    Text(
                        "דילוג", style = Type.Small.copy(color = Mk.TextFaint), textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().pressable(onClick = state::skipBattery).padding(12.dp),
                    )
                }
                else -> when (voice) {
                    VoiceState.READY -> Step(
                        icon = MkIcons.Wave, tint = Mk.Violet, n = 3,
                        title = "קול בעברית",
                        body = "הקול העברי של Google מוכן. לחיצה על הכפתור תשמיע בדיקה קצרה, ומכאן הכל עובד לבד.",
                        button = "סיום והשמעת בדיקה", onClick = state::finishOnboarding,
                    )
                    VoiceState.NO_ENGINE -> Step(
                        icon = MkIcons.Wave, tint = Mk.Amber, n = 3,
                        title = "צריך את הקול של Google",
                        body = "מנוע הדיבור של Samsung לא מדבר עברית. התקן את ״Speech Services by Google״ מחנות Play וחזור לכאן.",
                        button = "התקנה מחנות Play", onClick = state::fixVoice,
                    )
                    VoiceState.NO_HEBREW -> Step(
                        icon = MkIcons.Wave, tint = Mk.Amber, n = 3,
                        title = "חסר קול עברי",
                        body = "מנוע הדיבור של Google מותקן, אבל הקול העברי עוד לא הורד לטלפון. הורד את ״עברית (ישראל)״ וחזור לכאן.",
                        button = "הורדת הקול העברי", onClick = state::fixVoice,
                    )
                    VoiceState.CHECKING -> Step(
                        icon = MkIcons.Wave, tint = Mk.Violet, n = 3,
                        title = "בודק את הקול…",
                        body = "בודק שמנוע הדיבור של Google והקול העברי מותקנים.",
                        button = "רגע…", enabled = false, onClick = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun StepBars(step: Int) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) { i ->
            val fill by animateFloatAsState(if (i <= step) 1f else 0f, tween(500, easing = FastOutSlowInEasing), label = "bar")
            Box(
                Modifier.weight(1f).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
                    .drawBehind {
                        // Fill from the start edge (right in RTL).
                        val w = size.width * fill
                        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f
                        drawRect(Mk.Accent, topLeft = Offset(x, 0f), size = size.copy(width = w))
                    }
            )
        }
    }
}

@Composable
private fun Step(
    icon: ImageVector, tint: Color, n: Int, title: String, body: String, button: String,
    enabled: Boolean = true, onClick: () -> Unit, extra: (@Composable () -> Unit)? = null,
) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(40.dp))
            HeroBadge(icon, tint)
            Spacer(Modifier.height(36.dp))
            Text("שלב $n מתוך 3", style = Type.Label.copy(color = tint))
            Spacer(Modifier.height(10.dp))
            Text(title, style = Type.Display)
            Spacer(Modifier.height(12.dp))
            Text(body, style = Type.Body.copy(fontSize = Type.CardTitle.fontSize, lineHeight = Type.Display.lineHeight * 0.75f))
            Spacer(Modifier.height(24.dp))
            extra?.invoke()
            Spacer(Modifier.height(16.dp))
        }
        PrimaryButton(button, enabled = enabled, onClick = onClick)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun HeroBadge(icon: ImageVector, tint: Color) {
    val t = rememberInfiniteTransition(label = "hero")
    val breathe by t.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b")
    Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(132.dp).scale(breathe).drawBehind {
                drawCircle(Brush.radialGradient(listOf(tint.copy(alpha = 0.35f), Color.Transparent)))
            }
        )
        Box(
            Modifier.size(88.dp).clip(CircleShape).background(Mk.SurfaceHigh).border(1.dp, tint.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = tint, modifier = Modifier.size(40.dp)) }
    }
}
