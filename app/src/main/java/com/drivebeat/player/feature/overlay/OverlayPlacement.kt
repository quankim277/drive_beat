package com.drivebeat.player.feature.overlay

data class OverlayPosition(val x: Int, val y: Int)

/** Free area of the screen in px, with the status bar and a small margin already left out. */
data class OverlayArea(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    /** Moves [wanted] just enough to keep a [width] x [height] window fully visible. */
    fun fit(wanted: OverlayPosition, width: Int, height: Int) = OverlayPosition(
        x = wanted.x.coerceIn(left, maxOf(left, right - width)),
        y = wanted.y.coerceIn(top, maxOf(top, bottom - height)),
    )

    /** Where a bubble at [position] goes when its size changes: same centre, but still docked if it was on the right edge. */
    fun resized(position: OverlayPosition, oldSize: Int, newSize: Int): OverlayPosition {
        val shift = (oldSize - newSize) / 2
        val docked = position.x + oldSize >= right
        return fit(OverlayPosition(if (docked) right - newSize else position.x + shift, position.y + shift), newSize, newSize)
    }

    /** Right edge, above the middle: clear of the launcher's rail (left) and map buttons (bottom right). */
    fun defaultPosition(size: Int) = fit(OverlayPosition(right, top + (bottom - top) / 3), size, size)
}
