package com.tuapp.trackpad

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class MouseAccessibilityService : AccessibilityService() {

    companion object {
        var instance: MouseAccessibilityService? = null
    }

    private var activeStroke: GestureDescription.StrokeDescription? = null
    private var lastX = 0f
    private var lastY = 0f

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }

    fun click(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 45)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun longPress(x: Float, y: Float) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 600)
        dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun startDrag(x: Float, y: Float) {
        lastX = x
        lastY = y
        val path = Path().apply { moveTo(x, y) }
        activeStroke = GestureDescription.StrokeDescription(path, 0, 50, true)
        dispatchGesture(GestureDescription.Builder().addStroke(activeStroke!!).build(), null, null)
    }

    fun moveDrag(x: Float, y: Float) {
        val current = activeStroke ?: return
        val path = Path().apply {
            moveTo(lastX, lastY)
            lineTo(x, y)
        }
        lastX = x
        lastY = y
        activeStroke = current.continueStroke(path, 0, 20, true)
        dispatchGesture(GestureDescription.Builder().addStroke(activeStroke!!).build(), null, null)
    }

    fun endDrag(x: Float, y: Float) {
        val current = activeStroke ?: return
        val path = Path().apply {
            moveTo(lastX, lastY)
            lineTo(x, y)
        }
        val finalStroke = current.continueStroke(path, 0, 20, false)
        activeStroke = null
        dispatchGesture(GestureDescription.Builder().addStroke(finalStroke).build(), null, null)
    }
}
