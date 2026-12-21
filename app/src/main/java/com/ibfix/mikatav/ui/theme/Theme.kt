package com.ibfix.mikatav.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ibfix.mikatav.R

object Mk {
    val Bg = Color(0xFF08090E)
    val Surface = Color(0xFF11131B)
    val SurfaceHigh = Color(0xFF181B26)
    val Stroke = Color(0x14FFFFFF)
    val Text = Color(0xFFF4F5F9)
    val TextDim = Color(0xFF9198AB)
    val TextFaint = Color(0xFF5E6477)
    val Violet = Color(0xFF9A8CFF)
    val Indigo = Color(0xFF6F7BFF)
    val Mint = Color(0xFF45E3C8)
    val Danger = Color(0xFFFF6B7A)
    val Amber = Color(0xFFFFC15E)
    val WaGreen = Color(0xFF3DDC84)
    val MailRed = Color(0xFFFF7A6B)

    /** The one corner radius used by every container in the app. */
    val Radius = 24.dp
    val Shape = RoundedCornerShape(Radius)

    val Accent = Brush.linearGradient(listOf(Violet, Mint))
    val AccentButton = Brush.linearGradient(listOf(Color(0xFF8E7DFF), Color(0xFF5F86FF)))
}

@OptIn(ExperimentalTextApi::class)
private fun heebo(w: Int) = Font(
    R.font.heebo, weight = FontWeight(w),
    variationSettings = FontVariation.Settings(FontVariation.weight(w)),
)

val Heebo = FontFamily(heebo(400), heebo(500), heebo(600), heebo(700), heebo(800), heebo(900))

object Type {
    val Hero = TextStyle(fontFamily = Heebo, fontWeight = FontWeight(900), fontSize = 64.sp, lineHeight = 64.sp, color = Mk.Text)
    val Display = TextStyle(fontFamily = Heebo, fontWeight = FontWeight(900), fontSize = 34.sp, lineHeight = 40.sp, color = Mk.Text)
    val Title = TextStyle(fontFamily = Heebo, fontWeight = FontWeight(800), fontSize = 26.sp, lineHeight = 32.sp, color = Mk.Text)
    val CardTitle = TextStyle(fontFamily = Heebo, fontWeight = FontWeight(700), fontSize = 19.sp, lineHeight = 24.sp, color = Mk.Text)
    val Body = TextStyle(fontFamily = Heebo, fontWeight = FontWeight(400), fontSize = 16.sp, lineHeight = 24.sp, color = Mk.TextDim)
    val Small = TextStyle(fontFamily = Heebo, fontWeight = FontWeight(500), fontSize = 14.sp, lineHeight = 19.sp, color = Mk.TextDim)
    val Label = TextStyle(fontFamily = Heebo, fontWeight = FontWeight(700), fontSize = 13.sp, lineHeight = 16.sp, color = Mk.TextFaint, letterSpacing = 0.4.sp)
    val Button = TextStyle(fontFamily = Heebo, fontWeight = FontWeight(800), fontSize = 18.sp, lineHeight = 22.sp, color = Color.White)
}

@Composable
fun MiKatavTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Mk.Violet, secondary = Mk.Mint, background = Mk.Bg, surface = Mk.Surface,
            onPrimary = Color.White, onBackground = Mk.Text, onSurface = Mk.Text, error = Mk.Danger,
        ),
        typography = MaterialTheme.typography.copy(bodyLarge = Type.Body),
        content = content,
    )
}
