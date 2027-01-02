package io.github.monstorix.geolace.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.monstorix.geolace.animation.AnimationAspect
import io.github.monstorix.geolace.animation.AnimationBackground
import io.github.monstorix.geolace.animation.AnimationFrameRate
import io.github.monstorix.geolace.animation.AnimationLoopMode
import io.github.monstorix.geolace.animation.AnimationOrder
import io.github.monstorix.geolace.animation.AnimationTempo
import io.github.monstorix.geolace.animation.AnimationVideoQuality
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
        assertEquals(3f, initial.animationDurationSeconds, 0.01f)
        assertEquals(AnimationOrder.SEQUENTIAL, initial.animationOrder)
        assertEquals(AnimationTempo.STANDARD, initial.animationTempo)
        assertEquals(AnimationLoopMode.NONE, initial.animationLoopMode)
        assertFalse(initial.animationCopyTransition)
        assertEquals(AnimationAspect.ORIGINAL, initial.animationAspect)
        assertEquals(AnimationBackground.ORIGINAL, initial.animationBackground)
        assertEquals(AnimationVideoQuality.HD_720, initial.animationQuality)
        assertEquals(AnimationFrameRate.FPS_30, initial.animationFrameRate)

        val changed = AppSettings(
            themeMode = ThemeMode.LIGHT,
            appearanceMode = AppearanceMode.SYSTEM,
            welcomeCompleted = true,
            defaultInkThickness = 42f,
            defaultClosedFilled = false,
            oneHandedMode = OneHandedMode.LEFT,
            showToolbar = false,
            animationDurationSeconds = 5.5f,
            animationOrder = AnimationOrder.SIMULTANEOUS,
            animationTempo = AnimationTempo.CRISP,
            animationLoopMode = AnimationLoopMode.PING_PONG,
            animationCopyTransition = true,
            animationAspect = AnimationAspect.SQUARE,
            animationBackground = AnimationBackground.APP,
            animationQuality = AnimationVideoQuality.FHD_1080,
            animationFrameRate = AnimationFrameRate.FPS_60
        )
        store.save(changed)
        assertEquals(changed, store.load())
    }

    @Test
    fun clampsAnimationDurationWhenStoredOrLoaded() {
        val store = store()
        store.save(AppSettings(animationDurationSeconds = 99f))
        assertEquals(8f, store.load().animationDurationSeconds, 0.01f)
        store.save(AppSettings(animationDurationSeconds = 0.2f))
        assertEquals(1.5f, store.load().animationDurationSeconds, 0.01f)
    }
}
