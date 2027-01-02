package io.github.monstorix.geolace.data

import android.content.Context
import io.github.monstorix.geolace.animation.AnimationAspect
import io.github.monstorix.geolace.animation.AnimationBackground
import io.github.monstorix.geolace.animation.AnimationFrameRate
import io.github.monstorix.geolace.animation.AnimationLoopMode
import io.github.monstorix.geolace.animation.AnimationOrder
import io.github.monstorix.geolace.animation.AnimationTempo
import io.github.monstorix.geolace.animation.AnimationVideoQuality
import io.github.monstorix.geolace.model.DEFAULT_INK_THICKNESS

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AppearanceMode(val key: String) {
    BRAND("brand"),
    SYSTEM("system");

    companion object {
        fun fromKey(key: String?): AppearanceMode = entries.firstOrNull { it.key == key } ?: BRAND
    }
}

enum class OneHandedMode(val key: String) {
    OFF("off"),
    LEFT("left"),
    RIGHT("right");

    companion object {
        fun fromKey(key: String?): OneHandedMode = entries.firstOrNull { it.key == key } ?: OFF
    }
}

const val MIN_ANIMATION_DURATION_SECONDS = 1.5f
const val DEFAULT_ANIMATION_DURATION_SECONDS = 3f
const val MAX_ANIMATION_DURATION_SECONDS = 8f

fun clampAnimationDurationSeconds(value: Float): Float =
    if (value.isFinite()) {
        value.coerceIn(MIN_ANIMATION_DURATION_SECONDS, MAX_ANIMATION_DURATION_SECONDS)
    } else {
        DEFAULT_ANIMATION_DURATION_SECONDS
    }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val appearanceMode: AppearanceMode = AppearanceMode.BRAND,
    val welcomeCompleted: Boolean = false,
    val defaultInkThickness: Float = DEFAULT_INK_THICKNESS,
    val defaultClosedFilled: Boolean = true,
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
    val showToolbar: Boolean = true,
    val animationDurationSeconds: Float = DEFAULT_ANIMATION_DURATION_SECONDS,
    val animationOrder: AnimationOrder = AnimationOrder.SEQUENTIAL,
    val animationTempo: AnimationTempo = AnimationTempo.STANDARD,
    val animationLoopMode: AnimationLoopMode = AnimationLoopMode.NONE,
    val animationCopyTransition: Boolean = false,
    val animationAspect: AnimationAspect = AnimationAspect.ORIGINAL,
    val animationBackground: AnimationBackground = AnimationBackground.ORIGINAL,
    val animationQuality: AnimationVideoQuality = AnimationVideoQuality.HD_720,
    val animationFrameRate: AnimationFrameRate = AnimationFrameRate.FPS_30
)

/** Small, local-only preference store. No account, analytics or network state is kept here. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("geolace_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, null)),
        appearanceMode = AppearanceMode.fromKey(prefs.getString(KEY_APPEARANCE, null)),
        welcomeCompleted = prefs.getBoolean(KEY_WELCOME, false),
        defaultInkThickness = prefs.getFloat(KEY_THICKNESS, DEFAULT_INK_THICKNESS)
            .coerceIn(1f, MAX_THICKNESS),
        defaultClosedFilled = prefs.getBoolean(KEY_CLOSED_FILLED, true),
        oneHandedMode = OneHandedMode.fromKey(prefs.getString(KEY_ONE_HANDED, null)),
        showToolbar = prefs.getBoolean(KEY_SHOW_TOOLBAR, true),
        animationDurationSeconds = clampAnimationDurationSeconds(
            prefs.getFloat(KEY_ANIMATION_DURATION, DEFAULT_ANIMATION_DURATION_SECONDS)
        ),
        animationOrder = AnimationOrder.fromKey(prefs.getString(KEY_ANIMATION_ORDER, null)),
        animationTempo = AnimationTempo.fromKey(prefs.getString(KEY_ANIMATION_TEMPO, null)),
        animationLoopMode = prefs.getString(KEY_ANIMATION_LOOP_MODE, null)
            ?.let { stored -> AnimationLoopMode.entries.firstOrNull { it.key == stored } }
            ?: if (prefs.getBoolean(KEY_ANIMATION_LOOP, false)) {
                AnimationLoopMode.FORWARD
            } else {
                AnimationLoopMode.NONE
            },
        animationCopyTransition = prefs.getBoolean(KEY_ANIMATION_COPY_TRANSITION, false),
        animationAspect = AnimationAspect.fromKey(prefs.getString(KEY_ANIMATION_ASPECT, null)),
        animationBackground = AnimationBackground.fromKey(prefs.getString(KEY_ANIMATION_BACKGROUND, null)),
        animationQuality = AnimationVideoQuality.fromKey(prefs.getString(KEY_ANIMATION_QUALITY, null)),
        animationFrameRate = AnimationFrameRate.fromKey(prefs.getString(KEY_ANIMATION_FRAME_RATE, null))
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, settings.themeMode.key)
            .putString(KEY_APPEARANCE, settings.appearanceMode.key)
            .putBoolean(KEY_WELCOME, settings.welcomeCompleted)
            .putFloat(KEY_THICKNESS, settings.defaultInkThickness.coerceIn(1f, MAX_THICKNESS))
            .putBoolean(KEY_CLOSED_FILLED, settings.defaultClosedFilled)
            .putString(KEY_ONE_HANDED, settings.oneHandedMode.key)
            .putBoolean(KEY_SHOW_TOOLBAR, settings.showToolbar)
            .putFloat(
                KEY_ANIMATION_DURATION,
                clampAnimationDurationSeconds(settings.animationDurationSeconds)
            )
            .putString(KEY_ANIMATION_ORDER, settings.animationOrder.key)
            .putString(KEY_ANIMATION_TEMPO, settings.animationTempo.key)
            .putString(KEY_ANIMATION_LOOP_MODE, settings.animationLoopMode.key)
            .remove(KEY_ANIMATION_LOOP)
            .putBoolean(KEY_ANIMATION_COPY_TRANSITION, settings.animationCopyTransition)
            .putString(KEY_ANIMATION_ASPECT, settings.animationAspect.key)
            .putString(KEY_ANIMATION_BACKGROUND, settings.animationBackground.key)
            .putString(KEY_ANIMATION_QUALITY, settings.animationQuality.key)
            .putString(KEY_ANIMATION_FRAME_RATE, settings.animationFrameRate.key)
            .apply()
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_APPEARANCE = "appearance_mode"
        const val KEY_WELCOME = "welcome_completed"
        const val KEY_THICKNESS = "default_ink_thickness"
        const val KEY_CLOSED_FILLED = "default_closed_filled"
        const val KEY_ONE_HANDED = "one_handed_mode"
        const val KEY_SHOW_TOOLBAR = "show_toolbar"
        const val KEY_ANIMATION_DURATION = "animation_duration_seconds"
        const val KEY_ANIMATION_ORDER = "animation_order"
        const val KEY_ANIMATION_TEMPO = "animation_tempo"
        const val KEY_ANIMATION_LOOP = "animation_loop"
        const val KEY_ANIMATION_LOOP_MODE = "animation_loop_mode"
        const val KEY_ANIMATION_COPY_TRANSITION = "animation_copy_transition"
        const val KEY_ANIMATION_ASPECT = "animation_aspect"
        const val KEY_ANIMATION_BACKGROUND = "animation_background"
        const val KEY_ANIMATION_QUALITY = "animation_quality"
        const val KEY_ANIMATION_FRAME_RATE = "animation_frame_rate"
        const val MAX_THICKNESS = 200_000f
    }
}
