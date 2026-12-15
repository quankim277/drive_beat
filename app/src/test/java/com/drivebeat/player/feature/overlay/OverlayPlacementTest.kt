package com.drivebeat.player.feature.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayPlacementTest {
    private val area = OverlayArea(left = 4, top = 30, right = 796, bottom = 476)

    @Test fun `position inside the screen is kept`() =
        assertEquals(OverlayPosition(100, 200), area.fit(OverlayPosition(100, 200), 80, 80))

    @Test fun `bar opened from a bubble on the right edge stays on screen`() =
        assertEquals(OverlayPosition(262, 200), area.fit(OverlayPosition(716, 200), 534, 80))

    @Test fun `off-screen positions come back`() {
        assertEquals(OverlayPosition(4, 30), area.fit(OverlayPosition(-50, -50), 80, 80))
        assertEquals(OverlayPosition(716, 396), area.fit(OverlayPosition(5000, 5000), 80, 80))
    }

    @Test fun `window wider than the screen starts at the left edge`() =
        assertEquals(OverlayPosition(4, 30), area.fit(OverlayPosition(50, 30), 2000, 80))

    @Test fun `resizing keeps the centre`() =
        assertEquals(OverlayPosition(109, 209), area.resized(OverlayPosition(100, 200), 80, 62))

    @Test fun `resizing keeps a bubble docked on the right edge`() {
        assertEquals(OverlayPosition(734, 209), area.resized(OverlayPosition(716, 200), 80, 62))
        assertEquals(OverlayPosition(716, 200), area.resized(OverlayPosition(734, 209), 62, 80))
    }

    @Test fun `default is fully visible on the right`() =
        assertEquals(OverlayPosition(716, 178), area.defaultPosition(80))
}
