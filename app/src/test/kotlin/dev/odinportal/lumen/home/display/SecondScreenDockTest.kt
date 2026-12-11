package dev.odinportal.lumen.home.display

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The second screen's dock: adding and removing from Apps, its limit, and only installed apps shown. */
class SecondScreenDockTest {
    @Test
    fun `toggle adds to the end and removes`() {
        val added = SecondScreenDock.toggle(listOf("a"), "b")
        assertEquals(listOf("a", "b"), added)
        assertEquals(listOf("b"), SecondScreenDock.toggle(added, "a"))
    }

    @Test
    fun `a full dock takes no more but still lets one go`() {
        val full = (1..SecondScreenDock.MAX_APPS).map { "app$it" }
        assertEquals(full, SecondScreenDock.toggle(full, "extra"))
        assertNull(SecondScreenDock.label(full, "extra"))
        assertEquals(SecondScreenDock.REMOVE, SecondScreenDock.label(full, "app1"))
        assertEquals(full - "app1", SecondScreenDock.toggle(full, "app1"))
    }

    @Test
    fun `label says add for an app not on the dock`() {
        assertEquals(SecondScreenDock.ADD, SecondScreenDock.label(emptyList(), "a"))
    }

    @Test
    fun `shown keeps order, drops uninstalled apps and repeats`() {
        val installed = setOf("a", "c")
        assertEquals(listOf("c", "a"), SecondScreenDock.shown(listOf("c", "b", "a", "c")) { it in installed })
    }
}

/** Lumen in front brings the second screen back when it isn't up, or is up but covered (Home on that screen). */
class SecondScreenNeedsShowingTest {
    @Test
    fun `shows when not up, when covered, or on another display`() {
        org.junit.Assert.assertTrue(SecondScreenPick.needsShowing(target = 2, shownOn = null, visible = false))
        org.junit.Assert.assertTrue(SecondScreenPick.needsShowing(target = 2, shownOn = 2, visible = false))
        org.junit.Assert.assertTrue(SecondScreenPick.needsShowing(target = 2, shownOn = 3, visible = true))
    }

    @Test
    fun `leaves it when up and visible, or with no target`() {
        org.junit.Assert.assertFalse(SecondScreenPick.needsShowing(target = 2, shownOn = 2, visible = true))
        org.junit.Assert.assertFalse(SecondScreenPick.needsShowing(target = null, shownOn = null, visible = false))
    }
}
