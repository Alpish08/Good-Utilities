package com.tools.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Immutable
data class OneUiColors(
    val background: Color,
    val card: Color,
    val text: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val tonal: Color,
    val divider: Color,
    val switchOff: Color,
    val error: Color,
    val sliderTrack: Color,
    /** Pop-up menus and dialogs. */
    val popup: Color,
    val success: Color,
    val isDark: Boolean,
)

/** Samsung's primary blue. */
val SamsungBlue = Color(0xFF3679FD)

private val Light = OneUiColors(
    background = Color(0xFFF4F4F7), card = Color.White.copy(alpha = 0.86f),
    text = Color(0xFF111114), textSecondary = Color(0xFF79797D),
    accent = SamsungBlue, onAccent = Color.White, accentContainer = Color(0xFFE1EAFF),
    tonal = Color(0xFFE7E7EA), divider = Color(0x14000008), switchOff = Color(0xFFC4C4C8),
    error = Color(0xFFE5383B), sliderTrack = Color(0xFFD3D3D6), success = Color(0xFF3BB54A), isDark = false,
    popup = Color.White,
)

// Sampled from One UI 8.5 system apps (Settings, Modes and Routines): Samsung's dark grays are
// slightly cool (a touch of blue), never neutral or warm.
private val Dark = OneUiColors(
    // Cards are slightly see-through so the page glow shows faintly; over plain black they look the same as before.
    background = Color(0xFF010102), card = Color(0xFF1D1D21).copy(alpha = 0.8f),
    text = Color(0xFFFAFAFC), textSecondary = Color(0xFF9B9BA0),
    accent = SamsungBlue, onAccent = Color.White, accentContainer = Color(0xFF16264A),
    tonal = Color(0xFF2A2A2D), divider = Color(0x1AFFFFFF), switchOff = Color(0xFF5A5A5E),
    error = Color(0xFFFF5A5F), sliderTrack = Color(0xFF5F5F61), success = Color(0xFF4CD964), isDark = true,
    popup = Color(0xFF262629), // a touch of blue like the other dark surfaces (pure grey read as warm beside them)
)

/**
 * The colour palette's accent (Home › ⋮ › Color palette): switches, checks, blue text, buttons, sliders and dice take
 * it. Midnight keeps Samsung's own blue; the others match the app icon's colour for that palette. Light mode uses a
 * deeper shade so it reads on white.
 */
private fun OneUiColors.withPalette(style: GlowStyle): OneUiColors {
    fun c(v: Long) = Color(v)
    // accent, text on it, tinted container
    val (a, on, box) = when (style) {
        GlowStyle.Midnight, GlowStyle.Amoled -> return this
        GlowStyle.Amethyst -> if (isDark) Triple(c(0xFF8B5CF6), Color.White, c(0xFF2A1E4A)) else Triple(c(0xFF7448E0), Color.White, c(0xFFEDE5FF))
        GlowStyle.Lagoon -> if (isDark) Triple(c(0xFF1FB5AD), Color.White, c(0xFF0F3533)) else Triple(c(0xFF0C8F88), Color.White, c(0xFFD9F3F1))
        GlowStyle.Moss -> if (isDark) Triple(c(0xFF3DBE68), Color.White, c(0xFF143521)) else Triple(c(0xFF1F9A4C), Color.White, c(0xFFDDF3E3))
        GlowStyle.Ember -> if (isDark) Triple(c(0xFFF59A1B), c(0xFF1A1205), c(0xFF3D2A0E)) else Triple(c(0xFFD9730B), Color.White, c(0xFFFFEBD3))
        GlowStyle.Rosewood -> if (isDark) Triple(c(0xFFF0508A), Color.White, c(0xFF41162A)) else Triple(c(0xFFD9356F), Color.White, c(0xFFFFE1EC))
        GlowStyle.Graphite -> if (isDark) Triple(c(0xFFC2C2C8), c(0xFF111114), c(0xFF2E2E33)) else Triple(c(0xFF55555C), Color.White, c(0xFFE6E6EA))
    }
    return copy(accent = a, onAccent = on, accentContainer = box)
}

/** Icon-circle colors in the style of Samsung Settings' top-level list. */
object IconColors {
    val Red = Color(0xFFF0544C)
    val Orange = Color(0xFFF5822A)
    val Green = Color(0xFF4CB848)
    val Teal = Color(0xFF22B0A8)
    val Blue = SamsungBlue
    val Purple = Color(0xFF7B5CF5)
    val Pink = Color(0xFFEC4F86)
    val Yellow = Color(0xFFF2A922)
    val Gray = Color(0xFF8A8A90)
}

/** Samsung's system UI font family ("sec" = SamsungOne or the font chosen in Settings). */
val SamsungFont: FontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black).map {
        Font(DeviceFontFamilyName("sec"), weight = it)
    }
)

private val SamsungTypography = Typography().let { t ->
    fun TextStyle.sec() = copy(fontFamily = SamsungFont)
    Typography(
        displayLarge = t.displayLarge.sec(), displayMedium = t.displayMedium.sec(), displaySmall = t.displaySmall.sec(),
        headlineLarge = t.headlineLarge.sec(), headlineMedium = t.headlineMedium.sec(), headlineSmall = t.headlineSmall.sec(),
        titleLarge = t.titleLarge.sec(), titleMedium = t.titleMedium.sec(), titleSmall = t.titleSmall.sec(),
        bodyLarge = t.bodyLarge.sec(), bodyMedium = t.bodyMedium.sec(), bodySmall = t.bodySmall.sec(),
        labelLarge = t.labelLarge.sec(), labelMedium = t.labelMedium.sec(), labelSmall = t.labelSmall.sec(),
    )
}

private val LocalOneUi = staticCompositionLocalOf { Light }

object OneUi {
    val colors: OneUiColors
        @Composable @ReadOnlyComposable get() = LocalOneUi.current
    val CardRadius = 26.dp
    val CardShape = RoundedCornerShape(CardRadius)
}

/** One UI's light colours, e.g. for a page shown light while the phone is in dark mode. */
val OneUiLightColors: OneUiColors get() = Light.withPalette(Glow.style)

/** Draws [content] with [style]'s accent instead of the chosen one (the Color palette popup's preview). */
@Composable
fun PalettePreview(style: GlowStyle, content: @Composable () -> Unit) {
    val base = if (LocalOneUi.current.isDark) Dark else Light
    CompositionLocalProvider(LocalOneUi provides base.withPalette(style), content = content)
}

/** The palette popup's dot: [PalettePreview], except AMOLED shows black (its accent stays Midnight's blue). */
@Composable
fun PaletteSwatch(style: GlowStyle, content: @Composable () -> Unit) {
    val base = (if (LocalOneUi.current.isDark) Dark else Light).withPalette(style)
    val shown = if (style == GlowStyle.Amoled) base.copy(accent = Color.Black, onAccent = Color.White) else base
    CompositionLocalProvider(LocalOneUi provides shown, content = content)
}

/** Draws [content] in One UI's light colours, whatever the system theme. */
@Composable
fun OneUiLight(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalOneUi provides Light.withPalette(Glow.style),
        LocalContentColor provides Light.text,
        androidx.compose.foundation.LocalIndication provides PressHighlight.Light,
        content = content,
    )
}

@Composable
fun OneUiTheme(
    /** Like Samsung's apps, hide the status bar in landscape (swipe down to see it). Off for windows that manage their own bars. */
    landscapeHidesStatusBar: Boolean = true,
    /** true / false: dark or light whatever the phone's theme (Text editor's own setting); null follows the phone. */
    darkOverride: Boolean? = null,
    content: @Composable () -> Unit,
) {
    val dark = darkOverride ?: isSystemInDarkTheme()
    if (landscapeHidesStatusBar) LandscapeStatusBar()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.remember { Glow.load(ctx); UiStyle.load(ctx) }
    val c = (if (dark) Dark else Light).withPalette(Glow.style)
    val surface = c.card.compositeOver(c.background)
    val scheme = if (dark) darkColorScheme(primary = c.accent, background = c.background, surface = surface, onSurface = c.text)
    else lightColorScheme(primary = c.accent, background = c.background, surface = surface, onSurface = c.text)
    // System font: on Galaxy devices this resolves to SamsungOne.
    MaterialTheme(colorScheme = scheme, typography = SamsungTypography) {
        CompositionLocalProvider(
            LocalOneUi provides c,
            LocalContentColor provides c.text,
            androidx.compose.foundation.LocalIndication provides if (dark) PressHighlight.Dark else PressHighlight.Light,
        ) { NoKeyboardTextBox(content) }
    }
}

/**
 * Keeps the keyboard from covering the screen with its own text box in landscape (Gboard on stock Android, e.g. the
 * Retroid Pocket 6), so you type straight into the app's field. Compose already asks for no full screen, but Gboard
 * ignores that; the "no extract UI" flag is the one it honours.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun NoKeyboardTextBox(content: @Composable () -> Unit) {
    androidx.compose.ui.platform.InterceptPlatformTextInput(
        interceptor = { request, next ->
            next.startInputMethod(
                androidx.compose.ui.platform.PlatformTextInputMethodRequest { attrs ->
                    request.createInputConnection(attrs).also {
                        attrs.imeOptions = attrs.imeOptions or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                            android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN
                    }
                },
            )
        },
        content = content,
    )
}

/**
 * One UI's touch feedback: the pressed area softly fills with a translucent tint and fades back,
 * instead of Material's expanding ripple. Quick taps still show the full highlight briefly.
 */
class PressHighlight private constructor(private val color: Color) : androidx.compose.foundation.IndicationNodeFactory {
    override fun create(interactionSource: androidx.compose.foundation.interaction.InteractionSource): androidx.compose.ui.node.DelegatableNode =
        Node(interactionSource, color)

    override fun equals(other: Any?) = other is PressHighlight && other.color == color
    override fun hashCode() = color.hashCode()

    private class Node(
        private val source: androidx.compose.foundation.interaction.InteractionSource,
        private val color: Color,
    ) : androidx.compose.ui.Modifier.Node(), androidx.compose.ui.node.DrawModifierNode {
        private val alpha = androidx.compose.animation.core.Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                var pressJob: kotlinx.coroutines.Job? = null
                source.interactions.collect { i ->
                    when (i) {
                        is androidx.compose.foundation.interaction.PressInteraction.Press ->
                            pressJob = launch { alpha.animateTo(1f, androidx.compose.animation.core.tween(110)) }
                        is androidx.compose.foundation.interaction.PressInteraction.Release,
                        is androidx.compose.foundation.interaction.PressInteraction.Cancel -> launch {
                            pressJob?.join()
                            alpha.animateTo(0f, androidx.compose.animation.core.tween(320))
                        }
                    }
                }
            }
        }

        override fun androidx.compose.ui.graphics.drawscope.ContentDrawScope.draw() {
            drawContent()
            if (alpha.value > 0f) drawRect(color, alpha = alpha.value)
        }
    }

    companion object {
        val Light = PressHighlight(Color(0x14000000))
        val Dark = PressHighlight(Color(0x1FFFFFFF))
        /** Samsung's card rows and ⋮ menu items (SamsungPress): a brighter fill, 20 % white measured in Settings and Clock. */
        val RowDark = PressHighlight(Color(0x33FFFFFF))
        val RowLight = PressHighlight(Color(0x1F000000))
    }
}

/** Samsung's standard motion curve (fast start, long soft settle). */
val OneUiEasing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 0.25f, 0f, 1f)

/** Hides the status bar while the phone is in landscape (back on a swipe from the top), shows it in portrait. */
@Composable
private fun LandscapeStatusBar() {
    val view = androidx.compose.ui.platform.LocalView.current
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    androidx.compose.runtime.DisposableEffect(landscape) {
        var ctx: android.content.Context? = view.context
        while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) ctx = ctx.baseContext
        val window = (ctx as? android.app.Activity)?.window
        if (window != null) {
            val bars = androidx.core.view.WindowCompat.getInsetsController(window, view)
            bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (landscape) bars.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            else bars.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        }
        onDispose { }
    }
}
