package io.github.monstorix.geolace.data

import android.content.Context
import io.github.monstorix.geolace.model.DEFAULT_INK_THICKNESS

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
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

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val welcomeCompleted: Boolean = false,
    val defaultInkThickness: Float = DEFAULT_INK_THICKNESS,
    val defaultClosedFilled: Boolean = true,
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF
)

/** Small, local-only preference store. No account, analytics or network state is kept here. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("geolace_settings", Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        themeMode = ThemeMode.fromKey(prefs.getString(KEY_THEME, null)),
        welcomeCompleted = prefs.getBoolean(KEY_WELCOME, false),
        defaultInkThickness = prefs.getFloat(KEY_THICKNESS, DEFAULT_INK_THICKNESS)
            .coerceIn(1f, MAX_THICKNESS),
        defaultClosedFilled = prefs.getBoolean(KEY_CLOSED_FILLED, true),
        oneHandedMode = OneHandedMode.fromKey(prefs.getString(KEY_ONE_HANDED, null))
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, settings.themeMode.key)
            .putBoolean(KEY_WELCOME, settings.welcomeCompleted)
            .putFloat(KEY_THICKNESS, settings.defaultInkThickness.coerceIn(1f, MAX_THICKNESS))
            .putBoolean(KEY_CLOSED_FILLED, settings.defaultClosedFilled)
            .putString(KEY_ONE_HANDED, settings.oneHandedMode.key)
            .apply()
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_WELCOME = "welcome_completed"
        const val KEY_THICKNESS = "default_ink_thickness"
        const val KEY_CLOSED_FILLED = "default_closed_filled"
        const val KEY_ONE_HANDED = "one_handed_mode"
        const val MAX_THICKNESS = 200_000f
    }
}
