package com.ibfix.mikatav.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Hand-drawn line icons on a 24-unit grid (2-unit stroke, round caps). Tinted by Icon(tint = ...). */
object MkIcons {
    private fun line(name: String, vararg d: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            d.forEach {
                addPath(
                    pathData = addPathNodes(it), stroke = SolidColor(Color.White), strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    private const val BUBBLE = "M44,32 H64 A14,14 0 0 1 78,46 V56 A14,14 0 0 1 64,70 H47 L35.5,79.2 C34.6,79.9 33.6,79.3 33.9,78.2 L37,68.1 A14,14 0 0 1 30,56 V46 A14,14 0 0 1 44,32 Z"
    private const val BARS = "M42.2,48.2 a1.8,1.8 0 0 1 3.6,0 v5.6 a1.8,1.8 0 0 1 -3.6,0 z M48.2,44.2 a1.8,1.8 0 0 1 3.6,0 v13.6 a1.8,1.8 0 0 1 -3.6,0 z M54.2,40.2 a1.8,1.8 0 0 1 3.6,0 v21.6 a1.8,1.8 0 0 1 -3.6,0 z M60.2,44.2 a1.8,1.8 0 0 1 3.6,0 v13.6 a1.8,1.8 0 0 1 -3.6,0 z M66.2,48.2 a1.8,1.8 0 0 1 3.6,0 v5.6 a1.8,1.8 0 0 1 -3.6,0 z"

    /** The app mark (same shape as the launcher icon), filled, with the sound bars cut out. */
    val Logo: ImageVector = ImageVector.Builder("Logo", 48.dp, 48.dp, 52f, 52f).apply {
        // Launcher geometry: the bubble spans 30..78 x 32..80 of a 108 grid; shift it into a 52 box.
        addGroup(translationX = -28f, translationY = -30f)
        addPath(pathData = addPathNodes("$BUBBLE $BARS"), fill = SolidColor(Color.White), pathFillType = PathFillType.EvenOdd)
        clearGroup()
    }.build()

    val Sliders = line("Sliders", "M4 7h9", "M17 7h3", "M4 17h3", "M11 17h9", "M13 7a2 2 0 1 0 4 0a2 2 0 1 0 -4 0", "M7 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0")
    val Back = line("Back", "M5 12h14", "M13 6l6 6l-6 6")
    val Chevron = line("Chevron", "M15 6l-6 6l6 6")
    val Chat = line("Chat", "M20 11.5A8 8 0 0 1 8.4 18.6L4 20L5.4 15.8A8 8 0 1 1 20 11.5Z", "M9 11.5h.01", "M12 11.5h.01", "M15 11.5h.01")
    val Mail = line("Mail", "M3 6.5A1.5 1.5 0 0 1 4.5 5h15A1.5 1.5 0 0 1 21 6.5v11a1.5 1.5 0 0 1 -1.5 1.5h-15A1.5 1.5 0 0 1 3 17.5Z", "M3.5 6.5l8.5 6l8.5 -6")
    val Grid = line("Grid", "M4 5.5A1.5 1.5 0 0 1 5.5 4h3A1.5 1.5 0 0 1 10 5.5v3A1.5 1.5 0 0 1 8.5 10h-3A1.5 1.5 0 0 1 4 8.5Z", "M14 5.5A1.5 1.5 0 0 1 15.5 4h3A1.5 1.5 0 0 1 20 5.5v3A1.5 1.5 0 0 1 18.5 10h-3A1.5 1.5 0 0 1 14 8.5Z", "M4 15.5A1.5 1.5 0 0 1 5.5 14h3A1.5 1.5 0 0 1 10 15.5v3A1.5 1.5 0 0 1 8.5 20h-3A1.5 1.5 0 0 1 4 18.5Z", "M14 15.5A1.5 1.5 0 0 1 15.5 14h3A1.5 1.5 0 0 1 20 15.5v3A1.5 1.5 0 0 1 18.5 20h-3A1.5 1.5 0 0 1 14 18.5Z")
    val Bell = line("Bell", "M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 1.5h-15Z", "M10 21a2.2 2.2 0 0 0 4 0")
    val Battery = line("Battery", "M3 8.5A1.5 1.5 0 0 1 4.5 7h12A1.5 1.5 0 0 1 18 8.5v7a1.5 1.5 0 0 1 -1.5 1.5h-12A1.5 1.5 0 0 1 3 15.5Z", "M21 10.5v3", "M11.5 9l-2 3h3l-2 3")
    val Wave = line("Wave", "M4 10v4", "M8 7v10", "M12 4v16", "M16 7v10", "M20 10v4")
    val Headphones = line("Headphones", "M4 15v-3a8 8 0 0 1 16 0v3", "M4 15a2 2 0 0 1 2 -2h1v7H6a2 2 0 0 1 -2 -2Z", "M20 15a2 2 0 0 0 -2 -2h-1v7h1a2 2 0 0 0 2 -2Z")
    val Power = line("Power", "M12 3v8", "M6.3 6.8a8 8 0 1 0 11.4 0")
    val Check = line("Check", "M5 12.5l4.5 4.5L19 7.5")
    val Alert = line("Alert", "M10.3 3.9L2.6 17.5A2 2 0 0 0 4.3 20.5h15.4a2 2 0 0 0 1.7 -3L13.7 3.9a2 2 0 0 0 -3.4 0Z", "M12 9v4", "M12 16.5v.01")
    val Speaker = line("Speaker", "M4 9.5h3.5L12 5.5v13l-4.5 -4H4Z", "M15.5 9a4 4 0 0 1 0 6", "M18.5 6.5a8 8 0 0 1 0 11")
    val External = line("External", "M14 4h6v6", "M20 4l-9 9", "M18 14v4.5A1.5 1.5 0 0 1 16.5 20h-11A1.5 1.5 0 0 1 4 18.5v-11A1.5 1.5 0 0 1 5.5 6H10")
    val Shield = line("Shield", "M12 3l7 3v5.5c0 4.4 -3 8 -7 9.5c-4 -1.5 -7 -5.1 -7 -9.5V6Z", "M9 12l2 2l4 -4")
    val Glasses = line("Glasses", "M3.5 14a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0", "M13.5 14a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0", "M10.5 13.2a1.6 1.6 0 0 1 3 0", "M3.6 13.2L5.5 6.5H7", "M20.4 13.2L18.5 6.5H17")
    val Copy = line("Copy", "M9 9.5A1.5 1.5 0 0 1 10.5 8h8A1.5 1.5 0 0 1 20 9.5v9a1.5 1.5 0 0 1 -1.5 1.5h-8A1.5 1.5 0 0 1 9 18.5Z", "M15 8V5.5A1.5 1.5 0 0 0 13.5 4h-8A1.5 1.5 0 0 0 4 5.5v9A1.5 1.5 0 0 0 5.5 16H9")
}
