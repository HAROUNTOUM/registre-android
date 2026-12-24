package dz.estin.registre.core.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dz.estin.registre.R

// Same palette as static/css/app.css in the SCRUM repository.
val Navy = Color(0xFF17365D)
val NavyDeep = Color(0xFF102B50)
val Night = Color(0xFF070F1C)
val Crimson = Color(0xFFC62828)

private val LightColors = lightColorScheme(
    primary = Navy, onPrimary = Color.White,
    primaryContainer = Color(0xFFE7EEF8), onPrimaryContainer = NavyDeep,
    secondary = Crimson, onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7EEF8), onSecondaryContainer = NavyDeep,
    background = Color(0xFFF3F5F7), onBackground = Color(0xFF0F2138),
    surface = Color(0xFFF3F5F7), onSurface = Color(0xFF0F2138),
    surfaceVariant = Color(0xFFE8EDF3), onSurfaceVariant = Color(0xFF4F5F74),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color(0xFFE8EDF3),
    outline = Color(0xFF8493A6), outlineVariant = Color(0xFFDCE3EB),
    error = Crimson, onError = Color.White, errorContainer = Color(0xFFFCEBEB), onErrorContainer = Color(0xFF8E1B1B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8CB6EA), onPrimary = Color(0xFF08182C),
    primaryContainer = Color(0xFF1B3657), onPrimaryContainer = Color(0xFFDCE9F9),
    secondary = Color(0xFFFF6A5C), onSecondary = Color(0xFF2B0503),
    secondaryContainer = Color(0xFF1B3657), onSecondaryContainer = Color(0xFFDCE9F9),
    background = Night, onBackground = Color(0xFFEAF1F9),
    surface = Night, onSurface = Color(0xFFEAF1F9),
    surfaceVariant = Color(0xFF112438), onSurfaceVariant = Color(0xFF9FB2C8),
    surfaceContainerLowest = Color(0xFF0A1727), surfaceContainerLow = Color(0xFF0D1D30),
    surfaceContainer = Color(0xFF0D1D30), surfaceContainerHigh = Color(0xFF112438), surfaceContainerHighest = Color(0xFF182D45),
    outline = Color(0xFF6C8098), outlineVariant = Color(0xFF22374F),
    error = Color(0xFFFF8A80), onError = Color(0xFF3B0605), errorContainer = Color(0xFF4A1715), onErrorContainer = Color(0xFFFFDAD6),
)

/** Text on background pairs for statuses; colour never carries the meaning alone, a label goes with it. */
@Immutable
data class StatusColors(
    val ok: Pair<Color, Color>,
    val bad: Pair<Color, Color>,
    val warn: Pair<Color, Color>,
    val info: Pair<Color, Color>,
    val off: Pair<Color, Color>,
)

private val LightStatus = StatusColors(
    ok = Color(0xFF14613B) to Color(0xFFE6F5EC), bad = Color(0xFFA61F1F) to Color(0xFFFCEBEB),
    warn = Color(0xFF7D5107) to Color(0xFFFDF3DF), info = Color(0xFF1B557D) to Color(0xFFE8F2FA),
    off = Color(0xFF4F5F74) to Color(0xFFE8EDF3),
)
private val DarkStatus = StatusColors(
    ok = Color(0xFF7FDCA9) to Color(0xFF10301F), bad = Color(0xFFFF9D95) to Color(0xFF3D1614),
    warn = Color(0xFFF2C46D) to Color(0xFF35270B), info = Color(0xFF93C9F0) to Color(0xFF122D42),
    off = Color(0xFF9FB2C8) to Color(0xFF182D45),
)
val LocalStatusColors = staticCompositionLocalOf { LightStatus }

@OptIn(ExperimentalTextApi::class)
private fun instrument(weight: FontWeight) =
    Font(R.font.instrument_sans, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val InstrumentSans = FontFamily(
    instrument(FontWeight.Normal), instrument(FontWeight.Medium), instrument(FontWeight.SemiBold), instrument(FontWeight.Bold),
)

private val AppTypography = Typography().run {
    fun TextStyle.own(weight: FontWeight? = null) = copy(fontFamily = InstrumentSans, fontWeight = weight ?: fontWeight)
    copy(
        displaySmall = displaySmall.own(FontWeight.Bold).copy(letterSpacing = (-0.04).em, lineHeight = 40.sp),
        headlineMedium = headlineMedium.own(FontWeight.Bold).copy(letterSpacing = (-0.03).em),
        headlineSmall = headlineSmall.own(FontWeight.Bold).copy(letterSpacing = (-0.02).em),
        titleLarge = titleLarge.own(FontWeight.Bold).copy(letterSpacing = (-0.02).em),
        titleMedium = titleMedium.own(FontWeight.SemiBold), titleSmall = titleSmall.own(FontWeight.SemiBold),
        bodyLarge = bodyLarge.own(), bodyMedium = bodyMedium.own(), bodySmall = bodySmall.own(),
        labelLarge = labelLarge.own(FontWeight.SemiBold), labelMedium = labelMedium.own(FontWeight.SemiBold),
        labelSmall = labelSmall.own(FontWeight.Medium),
    )
}

@Composable
fun RegistreTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(20.dp)),
            content = content,
        )
    }
}
