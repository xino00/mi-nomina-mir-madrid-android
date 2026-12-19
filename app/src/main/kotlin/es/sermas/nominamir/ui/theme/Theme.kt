package es.sermas.nominamir.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

@Immutable
data class NominaExtendedColors(
    val pijama: Color,
    val receiptPaper: Color,
    val success: Color,
    val successContainer: Color
)

private val LightExtendedColors = NominaExtendedColors(
    pijama = PijamaLight,
    receiptPaper = PapelLight,
    success = VerdeOkLight,
    successContainer = VerdeOkTenueLight
)

private val DarkExtendedColors = NominaExtendedColors(
    pijama = PijamaDark,
    receiptPaper = PapelDark,
    success = VerdeOkDark,
    successContainer = VerdeOkTenueDark
)

val LocalNominaColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = SelloLight,
    onPrimary = SobreSelloLight,
    primaryContainer = SelloTenueLight,
    onPrimaryContainer = SobreSelloTenueLight,
    secondary = TintaLight,
    onSecondary = PapelLight,
    secondaryContainer = PijamaLight,
    onSecondaryContainer = TintaLight,
    tertiary = VerdeOkLight,
    onTertiary = Color.White,
    tertiaryContainer = VerdeOkTenueLight,
    onTertiaryContainer = VerdeOkLight,
    background = MesaLight,
    onBackground = TintaLight,
    surface = PapelLight,
    onSurface = TintaLight,
    surfaceVariant = PijamaSuaveLight,
    onSurfaceVariant = TintaSuaveLight,
    surfaceContainerLowest = PapelLight,
    surfaceContainerLow = PapelLight,
    surfaceContainer = PapelLight,
    surfaceContainerHigh = PijamaSuaveLight,
    surfaceContainerHighest = PijamaLight,
    outline = BordeCampoLight,
    outlineVariant = LineaLight,
    error = AvisoLight,
    onError = Color.White,
    errorContainer = AvisoTenueLight,
    onErrorContainer = SobreAvisoTenueLight
)

private val DarkColorScheme = darkColorScheme(
    primary = SelloDark,
    onPrimary = SobreSelloDark,
    primaryContainer = SelloTenueDark,
    onPrimaryContainer = SobreSelloTenueDark,
    secondary = TintaDark,
    onSecondary = MesaDark,
    secondaryContainer = PijamaDark,
    onSecondaryContainer = TintaDark,
    tertiary = VerdeOkDark,
    onTertiary = MesaDark,
    tertiaryContainer = VerdeOkTenueDark,
    onTertiaryContainer = VerdeOkDark,
    background = MesaDark,
    onBackground = TintaDark,
    surface = PapelDark,
    onSurface = TintaDark,
    surfaceVariant = PapelElevadoDark,
    onSurfaceVariant = TintaSuaveDark,
    surfaceContainerLowest = MesaDark,
    surfaceContainerLow = PapelDark,
    surfaceContainer = PapelDark,
    surfaceContainerHigh = PapelElevadoDark,
    surfaceContainerHighest = PijamaDark,
    outline = BordeCampoDark,
    outlineVariant = LineaDark,
    error = AvisoDark,
    onError = MesaDark,
    errorContainer = AvisoTenueDark,
    onErrorContainer = SobreAvisoTenueDark
)

enum class UiThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Composable
fun MiNominaMirTheme(
    themeMode: UiThemeMode = UiThemeMode.SYSTEM,
    onDarkThemeResolved: ((Boolean) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        UiThemeMode.SYSTEM -> isSystemInDarkTheme()
        UiThemeMode.LIGHT -> false
        UiThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, useDark) {
            view.context.findActivity()?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
            onDarkThemeResolved?.invoke(useDark)
            onDispose {}
        }
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val extendedColors = if (useDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalNominaColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NominaTypography,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
