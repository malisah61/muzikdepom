package com.mehmetalisahin.muzikdepom.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.mehmetalisahin.muzikdepom.R
import com.mehmetalisahin.muzikdepom.data.Source

/**
 * Görsel dil: plak rafı.
 *
 * Zemin koyu mürdüm, üstünde 70'lerin 45'lik kılıflarındaki düz baskı renkleri. Renk süs değil bilgi taşır:
 * her kaynağın kendi mürekkebi vardır ve listelerde parçanın sırtında görünür.
 */
object Ink {
    val Ground = Color(0xFF22152A)
    val Shelf = Color(0xFF2F1F3A)
    val ShelfHigh = Color(0xFF3E2B4C)
    val Cream = Color(0xFFF7EEDC)
    val Muted = Color(0xFFBDABC4)

    val Mustard = Color(0xFFF4B73F)
    val Coral = Color(0xFFF2665B)
    val Teal = Color(0xFF45BBA8)
    val Lilac = Color(0xFFB992E6)
    val Pistachio = Color(0xFFADCB5E)
    val Sand = Color(0xFFE6D3B1)

    /** Raftaki çalma listelerinin sırt renkleri; sırayla kullanılır. */
    val Spines = listOf(Teal, Lilac, Pistachio, Sand, Coral, Mustard)
}

val Source.ink: Color
    get() = when (this) {
        Source.AUDIUS -> Ink.Lilac
        Source.JAMENDO -> Ink.Teal
        Source.ARCHIVE -> Ink.Sand
        Source.RADIO -> Ink.Coral
        Source.YOUTUBE -> Ink.Cream
        Source.LINK -> Ink.Pistachio
    }

private val Display = FontFamily(Font(R.font.adventor_bold, FontWeight.Bold))
private val Body = FontFamily(
    Font(R.font.fira_regular, FontWeight.Normal),
    Font(R.font.fira_medium, FontWeight.Medium),
    Font(R.font.fira_semibold, FontWeight.SemiBold),
)

@Immutable
object Type {
    val screen = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 42.sp, letterSpacing = (-1.4).sp)
    val spine = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.8).sp)
    val playing = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 31.sp, letterSpacing = (-0.9).sp)
    val section = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 25.sp, letterSpacing = (-0.5).sp)
    val rank = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.8).sp)
    val title = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 21.sp)
    val card = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp)
    val body = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp)
    val meta = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp)
    val button = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
    val tab = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
    val time = TextStyle(fontFamily = Body, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, fontFeatureSettings = "tnum")
}

@Composable
fun DepoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Ink.Mustard,
            onPrimary = Ink.Ground,
            primaryContainer = Ink.ShelfHigh,
            onPrimaryContainer = Ink.Cream,
            secondary = Ink.Teal,
            onSecondary = Ink.Ground,
            background = Ink.Ground,
            onBackground = Ink.Cream,
            surface = Ink.Ground,
            onSurface = Ink.Cream,
            surfaceVariant = Ink.Shelf,
            onSurfaceVariant = Ink.Muted,
            surfaceContainerLowest = Ink.Ground,
            surfaceContainerLow = Ink.Shelf,
            surfaceContainer = Ink.Shelf,
            surfaceContainerHigh = Ink.Shelf,
            surfaceContainerHighest = Ink.ShelfHigh,
            inverseSurface = Ink.Cream,
            inverseOnSurface = Ink.Ground,
            inversePrimary = Ink.Ground,
            outline = Ink.Muted,
            outlineVariant = Ink.ShelfHigh,
            error = Ink.Coral,
            onError = Ink.Ground,
        ),
        typography = MaterialTheme.typography.copy(
            bodyLarge = Type.body,
            bodyMedium = Type.body,
            bodySmall = Type.meta,
            titleLarge = Type.section,
            titleMedium = Type.title,
            headlineSmall = Type.section,
            labelLarge = Type.button,
            labelMedium = Type.tab,
        ),
        content = content,
    )
}
