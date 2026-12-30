package io.github.monstorix.geolace.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AppSettingsTest {
    private fun store(): SettingsStore =
        SettingsStore(ApplicationProvider.getApplicationContext<Context>())

    @Test
    fun persistsAllSettingsAndRestoresDefaults() {
        val store = store()
        val initial = store.load()
        assertEquals(ThemeMode.SYSTEM, initial.themeMode)
        assertEquals(AppearanceMode.BRAND, initial.appearanceMode)
        assertFalse(initial.welcomeCompleted)
        assertEquals(15f, initial.defaultInkThickness, 0.01f)
        assertTrue(initial.defaultClosedFilled)
        assertEquals(OneHandedMode.OFF, initial.oneHandedMode)
        assertTrue(initial.showToolbar)

        val changed = AppSettings(
            themeMode = ThemeMode.LIGHT,
            appearanceMode = AppearanceMode.SYSTEM,
            welcomeCompleted = true,
            defaultInkThickness = 42f,
            defaultClosedFilled = false,
            oneHandedMode = OneHandedMode.LEFT,
            showToolbar = false
        )
        store.save(changed)
        assertEquals(changed, store.load())
    }
}
