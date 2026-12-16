package com.drivebeat.player.feature.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * Root of the overlay window. Taps go to the content; a movement beyond the touch slop is taken over
 * here and moves the window. Uses raw screen coordinates so that moving the window under the finger
 * does not feed back into the distance.
 */
@SuppressLint("ViewConstructor")
internal class DragFrame(
    context: Context,
    private val onTouch: () -> Unit,
    private val onTouchOutside: () -> Unit,
    private val onDragStart: () -> Unit,
    private val onDrag: (dx: Int, dy: Int) -> Unit,
    private val onDragEnd: () -> Unit,
) : FrameLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var dragging = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // The app below gets this touch too; here it only says that the user moved on.
        if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            onTouchOutside()
            return true
        }
        onTouch()
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            downX = ev.rawX
            downY = ev.rawY
            dragging = false
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        val moved = abs(ev.rawX - downX) > slop || abs(ev.rawY - downY) > slop
        if (ev.actionMasked == MotionEvent.ACTION_MOVE && !dragging && moved) {
            dragging = true
            onDragStart()
        }
        return dragging
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!dragging) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> onDrag((ev.rawX - downX).toInt(), (ev.rawY - downY).toInt())
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                onDragEnd()
            }
        }
        return true
    }
}
