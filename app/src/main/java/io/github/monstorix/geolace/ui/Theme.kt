package io.github.monstorix.geolace.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import io.github.monstorix.geolace.data.AppearanceMode
import io.github.monstorix.geolace.data.ThemeMode

val GeolaceCardShape = RoundedCornerShape(20.dp)
val GeolaceControlShape = RoundedCornerShape(12.dp)
val GeolaceMediaShape = RoundedCornerShape(16.dp)

@Stable
class SystemBarAppearanceController {
    var lightStatusBars by mutableStateOf<Boolean?>(null)
        private set
    var lightNavigationBars by mutableStateOf<Boolean?>(null)
        private set
    private var activeToken = 0
    private var nextToken = 0

    fun push(statusLight: Boolean?, navigationLight: Boolean?): Int {
        nextToken += 1
        activeToken = nextToken
        lightStatusBars = statusLight
        lightNavigationBars = navigationLight
        return activeToken
    }

    fun pop(token: Int) {
        if (token == activeToken) {
            lightStatusBars = null
            lightNavigationBars = null
        }
    }
}

val LocalSystemBarAppearance = staticCompositionLocalOf<SystemBarAppearanceController?> { null }

/** Temporarily overrides one or both system bar icon styles; null keeps the app theme default. */
@Composable
fun SystemBarIconAppearance(
    lightStatusBars: Boolean? = null,
    lightNavigationBars: Boolean? = null
) {
    val controller = LocalSystemBarAppearance.current ?: return
    DisposableEffect(controller, lightStatusBars, lightNavigationBars) {
        val token = controller.push(lightStatusBars, lightNavigationBars)
        onDispose { controller.pop(token) }
    }
}

/**
 * Geolace's own visual language: ink navy, warm paper, amber nodes and teal accents.
 * App appearance has exactly two sources: the Geolace brand palette, or the system's
 * dynamic wallpaper palette (Android 12+). Drawing colours are never themed — a drawing
 * always paints its stored background and colours.
 */
internal val LightColors = lightColorScheme(
    primary = Color(0xFF24586A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFC7E6EE),
    onPrimaryContainer = Color(0xFF072B36),
    secondary = Color(0xFF9A5B16),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE2C2),
    onSecondaryContainer = Color(0xFF321D00),
    tertiary = Color(0xFF3F6B3C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCECD5),
    onTertiaryContainer = Color(0xFF10230F),
    background = Color(0xFFF7F5F0),
    onBackground = Color(0xFF1A1C19),
    surface = Color(0xFFF7F5F0),
    onSurface = Color(0xFF1A1C19),
    surfaceVariant = Color(0xFFE2E4DC),
    onSurfaceVariant = Color(0xFF454841),
    outline = Color(0xFF767A73),
    outlineVariant = Color(0xFFC5C8C0),
    surfaceContainerLowest = Color(0xFFFFFDF9),
    surfaceContainerLow = Color(0xFFF1F0EA),
    surfaceContainer = Color(0xFFEBEAE4),
    surfaceContainerHigh = Color(0xFFE5E4DE),
    surfaceContainerHighest = Color(0xFFDFDED8),
    inverseSurface = Color(0xFF2F312E),
    inverseOnSurface = Color(0xFFF1F1EC),
    inversePrimary = Color(0xFF8FCFE0),
    scrim = Color(0xFF000000)
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFF8FCFE0),
    onPrimary = Color(0xFF00343F),
    primaryContainer = Color(0xFF1D4A57),
    onPrimaryContainer = Color(0xFFC7E6EE),
    secondary = Color(0xFFF4B56A),
    onSecondary = Color(0xFF4A2800),
    secondaryContainer = Color(0xFF6B3C05),
    onSecondaryContainer = Color(0xFFFFE2C2),
    tertiary = Color(0xFFA9D3A2),
    onTertiary = Color(0xFF16351A),
    tertiaryContainer = Color(0xFF2C4D2C),
    onTertiaryContainer = Color(0xFFDCECD5),
    background = Color(0xFF101312),
    onBackground = Color(0xFFE2E3DD),
    surface = Color(0xFF101312),
    onSurface = Color(0xFFE2E3DD),
    surfaceVariant = Color(0xFF454841),
    onSurfaceVariant = Color(0xFFC5C8C0),
    outline = Color(0xFF8F928B),
    outlineVariant = Color(0xFF454841),
    surfaceContainerLowest = Color(0xFF0B0E0D),
    surfaceContainerLow = Color(0xFF181B1A),
    surfaceContainer = Color(0xFF1C201E),
    surfaceContainerHigh = Color(0xFF262B28),
    surfaceContainerHighest = Color(0xFF313633),
    inverseSurface = Color(0xFFE2E3DD),
    inverseOnSurface = Color(0xFF2F312E),
    inversePrimary = Color(0xFF24586A),
    scrim = Color(0xFF000000)
)

private val GeolaceShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private val BaseTypography = Typography()
private val GeolaceTypography = BaseTypography.copy(
    displaySmall = BaseTypography.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineMedium = BaseTypography.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = BaseTypography.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = BaseTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = BaseTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = BaseTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
)

@Composable
fun GeolaceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    appearanceMode: AppearanceMode = AppearanceMode.BRAND,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val useSystemColors = appearanceMode == AppearanceMode.SYSTEM &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = if (useSystemColors) {
        runCatching {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }.getOrElse { if (dark) DarkColors else LightColors }
    } else {
        if (dark) DarkColors else LightColors
    }
    val view = LocalView.current
    val systemBars = remember { SystemBarAppearanceController() }
    val statusLightOverride = systemBars.lightStatusBars
    val navigationLightOverride = systemBars.lightNavigationBars
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = statusLightOverride ?: !dark
                isAppearanceLightNavigationBars = navigationLightOverride ?: !dark
            }
        }
    }
    CompositionLocalProvider(LocalSystemBarAppearance provides systemBars) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = GeolaceShapes,
            typography = GeolaceTypography,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun geolaceSliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    activeTickColor = Color.Transparent,
    inactiveTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
    inactiveTickColor = Color.Transparent
)

@Composable
fun geolaceSegmentColors() = androidx.compose.material3.SegmentedButtonDefaults.colors(
    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    activeBorderColor = MaterialTheme.colorScheme.primaryContainer,
    inactiveContainerColor = Color.Transparent,
    inactiveContentColor = MaterialTheme.colorScheme.onSurface,
    inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
)
