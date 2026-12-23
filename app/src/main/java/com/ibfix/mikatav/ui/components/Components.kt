package com.ibfix.mikatav.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.util.Log
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ibfix.mikatav.BuildConfig
import com.ibfix.mikatav.ui.theme.Mk
import com.ibfix.mikatav.ui.theme.Type

/** Dark background with two slow, subtle radial glows. */
@Composable
fun GlowBackground(content: @Composable BoxScope.() -> Unit) {
    val t = rememberInfiniteTransition(label = "glow")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift")
    Box(
        Modifier.fillMaxSize().background(Mk.Bg).drawBehind {
            val w = size.width; val h = size.height
            drawRect(
                Brush.radialGradient(
                    listOf(Mk.Indigo.copy(alpha = 0.26f), Mk.Violet.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(w * (0.62f - 0.18f * drift), h * 0.08f), radius = w * 1.05f,
                )
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Mk.Mint.copy(alpha = 0.07f), Color.Transparent),
                    center = Offset(w * (0.2f + 0.2f * drift), h * 0.78f), radius = w * 0.9f,
                )
            )
        },
        content = content,
    )
}

/** Subtle press-down scale used by every tappable surface. */
@Composable
fun Modifier.pressable(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.97f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "press")
    return this.scale(s).clickable(src, indication = null, enabled = enabled, role = role, onClick = onClick)
}

@Composable
fun MkCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    highlight: Color? = null,
    padding: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier.fillMaxWidth()
    val m = if (onClick != null) base.pressable(onClick = onClick) else base
    Column(
        m.clip(Mk.Shape)
            .background(Mk.Surface)
            .then(
                if (highlight != null) Modifier.background(
                    Brush.linearGradient(listOf(highlight.copy(alpha = 0.16f), Color.Transparent))
                ) else Modifier
            )
            .border(1.dp, highlight?.copy(alpha = 0.35f) ?: Mk.Stroke, Mk.Shape)
            .padding(padding),
        content = content,
    )
}

/** Rounded tinted square holding a line icon. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 48.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.34f)).background(tint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f)) }
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val alpha by animateFloatAsState(if (enabled) 1f else 0.45f, label = "a")
    Row(
        modifier.fillMaxWidth().height(62.dp).alpha(alpha)
            .pressable(enabled = enabled, onClick = onClick)
            .clip(Mk.Shape).background(Mk.AccentButton)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent))) }
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = Type.Button)
    }
}

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, tint: Color = Mk.Text, onClick: () -> Unit) {
    Row(
        modifier.height(50.dp).pressable(onClick = onClick)
            .clip(Mk.Shape).background(Mk.SurfaceHigh).border(1.dp, Mk.Stroke, Mk.Shape)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = Type.Button.copy(color = tint, fontSize = Type.Small.fontSize))
    }
}

/** Custom switch: gradient track when on, springy thumb. RTL-aware: "on" sits at the end. */
@Composable
fun MkToggle(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    val haptic = LocalHapticFeedback.current
    val x by animateDpAsState(if (checked) 24.dp else 0.dp, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "x")
    val off by animateColorAsState(if (checked) Color.Transparent else Color(0xFF2A2E3C), label = "c")
    val onAlpha by animateFloatAsState(if (checked) 1f else 0f, label = "o")
    Box(
        Modifier.width(56.dp).height(32.dp).alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Switch) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onChange(!checked) }
            .background(off)
            .drawBehind { drawRect(Mk.Accent, alpha = onAlpha) }
            .padding(4.dp),
    ) {
        Box(Modifier.offset(x = x).size(24.dp).clip(CircleShape).background(Color.White))
    }
}

/** Big announced-today ring. Progress fills against the next round "goal" (10, 20, 30...). */
@Composable
fun ProgressRing(count: Int, modifier: Modifier = Modifier, ringSize: Dp = 220.dp) {
    val goal = maxOf(10, ((count / 10) + 1) * 10)
    val target = (count.toFloat() / goal).coerceIn(0f, 1f)
    val p by animateFloatAsState(target, tween(1400, easing = FastOutSlowInEasing), label = "ring")
    val shown by animateFloatAsState(count.toFloat(), tween(1100, easing = FastOutSlowInEasing), label = "num")
    val spin = rememberInfiniteTransition(label = "spin")
    val sweepShift by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "s")
    Box(modifier.size(ringSize), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 16.dp.toPx()
            val inset = stroke * 1.4f
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val tl = Offset(inset, inset)
            // Faint tick marks around the ring.
            val r = size.minDimension / 2
            for (i in 0 until 60) {
                rotate(i * 6f) {
                    drawLine(Color.White.copy(alpha = if (i % 5 == 0) 0.10f else 0.04f), Offset(center.x, center.y - r + 2.dp.toPx()), Offset(center.x, center.y - r + (if (i % 5 == 0) 7 else 5).dp.toPx()), 1.5.dp.toPx(), StrokeCap.Round)
                }
            }
            drawArc(Color.White.copy(alpha = 0.06f), 0f, 360f, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
            if (p > 0.001f) {
                val brush = Brush.sweepGradient(listOf(Mk.Mint, Mk.Violet, Mk.Indigo, Mk.Mint), center)
                rotate(-90f) {
                    drawArc(brush, 0f, 360f * p, false, tl, arcSize, alpha = 0.18f, style = Stroke(stroke * 2.2f, cap = StrokeCap.Round))
                    drawArc(brush, 0f, 360f * p, false, tl, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                }
            }
            rotate(sweepShift) {
                drawCircle(Brush.radialGradient(listOf(Mk.Violet.copy(alpha = 0.10f), Color.Transparent), center, r * 0.62f), r * 0.62f)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(shown.toInt().toString(), style = Type.Hero)
            Text("הוקראו היום", style = Type.Small.copy(color = Mk.TextDim), textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun PulseDot(color: Color, active: Boolean) {
    val t = rememberInfiniteTransition(label = "pulse")
    val s by t.animateFloat(1f, 2.4f, infiniteRepeatable(tween(1600), RepeatMode.Restart), label = "s")
    val a by t.animateFloat(0.5f, 0f, infiniteRepeatable(tween(1600), RepeatMode.Restart), label = "a")
    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
        if (active) Box(Modifier.size(10.dp).scale(s).alpha(a).clip(CircleShape).background(color))
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
    }
}

/** Segmented control: one pill per option; the selected one slides a gradient fill. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    // More than three options don't fit one row of Hebrew labels: lay them out two per row.
    val rows = if (options.size > 3) options.indices.chunked(2) else listOf(options.indices.toList())
    Column(
        Modifier.fillMaxWidth().clip(Mk.Shape).background(Mk.Bg.copy(alpha = 0.6f)).border(1.dp, Mk.Stroke, Mk.Shape).padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        rows.forEach { idx -> SegmentRow(idx.map { it to options[it] }, selected, onSelect) }
    }
}

@Composable
private fun SegmentRow(items: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { (i, label) ->
            val on = i == selected
            val bgA by animateFloatAsState(if (on) 1f else 0f, tween(260), label = "seg")
            val tc by animateColorAsState(if (on) Color.White else Mk.TextDim, label = "tc")
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(Mk.Radius - 4.dp))
                    .drawBehind { drawRect(Mk.AccentButton, alpha = bgA) }
                    .clickable(role = Role.RadioButton) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(i) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                // One line, never wrapped or cut: at large system font sizes the label shrinks to fit
                // (down to a fixed 9dp, independent of the font scale) instead of truncating.
                val minSize = with(LocalDensity.current) { 9.dp.toSp() }
                BasicText(
                    label,
                    style = Type.Small.copy(fontWeight = Type.CardTitle.fontWeight, textAlign = TextAlign.Center),
                    color = { tc },
                    maxLines = 1,
                    softWrap = false,
                    autoSize = TextAutoSize.StepBased(minFontSize = minSize, maxFontSize = Type.Label.fontSize, stepSize = 0.5.sp),
                    onTextLayout = { r ->
                        if (BuildConfig.DEBUG && r.hasVisualOverflow) Log.w("MiKatav", "SEGMENT_OVERFLOW $label")
                    },
                )
            }
        }
    }
}

@Composable
fun SectionLabel(text: String) {
    Text(text, style = Type.Label, modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 2.dp))
}
