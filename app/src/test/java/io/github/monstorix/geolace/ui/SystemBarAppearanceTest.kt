package io.github.monstorix.geolace.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SystemBarAppearanceTest {
    @Test
    fun overridesRestoreAndOldTokensAreIgnored() {
        val controller = SystemBarAppearanceController()
        assertNull(controller.lightStatusBars)
        assertNull(controller.lightNavigationBars)

        val first = controller.push(statusLight = true, navigationLight = false)
        assertEquals(true, controller.lightStatusBars)
        assertEquals(false, controller.lightNavigationBars)

        val second = controller.push(statusLight = null, navigationLight = true)
        assertNull(controller.lightStatusBars)
        assertEquals(true, controller.lightNavigationBars)

        controller.pop(first)
        assertNull(controller.lightStatusBars)
        assertEquals(true, controller.lightNavigationBars)

        controller.pop(second)
        assertNull(controller.lightStatusBars)
        assertNull(controller.lightNavigationBars)
    }
}
