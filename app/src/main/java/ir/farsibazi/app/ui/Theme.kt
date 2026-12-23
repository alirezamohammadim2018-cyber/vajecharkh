package ir.farsibazi.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import ir.farsibazi.app.R
import ir.farsibazi.app.data.Settings

val Teal = Color(0xFF0F6E6A)
val Cream = Color(0xFFFFF8EF)
val Amber = Color(0xFFF4B860)
val Ink = Color(0xFF1F2D2C)
val Correct = Color(0xFF1B7F3B)
val Wrong = Color(0xFFC62828)
val TrailGray = Color(0xFF8A9493)

val fontNames = listOf("vazirmatn" to "وزیرمتن", "sahel" to "ساحل", "shabnam" to "شبنم", "samim" to "صمیم")

fun fontFamily(key: String): FontFamily = when (key) {
    "sahel" -> FontFamily(Font(R.font.sahel_regular))
    "shabnam" -> FontFamily(Font(R.font.shabnam_regular))
    "samim" -> FontFamily(Font(R.font.samim_regular))
    else -> FontFamily(Font(R.font.vazirmatn_regular), Font(R.font.vazirmatn_bold, FontWeight.Bold))
}

fun persianDigits(n: Int): String = n.toString().map { '۰' + (it - '0') }.joinToString("")

@Composable
fun FarsiTheme(settings: Settings, content: @Composable () -> Unit) {
    val family = fontFamily(settings.font)
    val base = Typography()
    val typography = Typography(
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
    )
    val colors = lightColorScheme(
        primary = Teal, onPrimary = Color.White, secondary = Amber,
        background = Cream, onBackground = Ink, surface = Color.White, onSurface = Ink,
    )
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides Density(density.density, density.fontScale * settings.fontScale),
    ) {
        MaterialTheme(colorScheme = colors, typography = typography, content = content)
    }
}
