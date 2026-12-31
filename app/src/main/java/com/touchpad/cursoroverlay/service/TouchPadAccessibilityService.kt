
package com.touchpad.cursoroverlay.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class TouchPadAccessibilityService : AccessibilityService() {

    private var isDragging = false
    private var stopRequested = false
    private var segmentInFlight = false

    private var dragX = 0f
    private var dragY = 0f

    private var pendingX: Float? = null
    private var pendingY: Float? = null

    private var currentStroke: GestureDescription.StrokeDescription? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        stopDrag()
    }

    fun performLeftClick(x: Float, y: Float) {
        dispatchTap(x, y, 50)
    }

    fun performDoubleClick(x: Float, y: Float) {
        dispatchTap(x, y, 50)
    }

    fun performLongClick(x: Float, y: Float) {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y)
        }

        dispatchGesture(
            GestureDescription.Builder()
                .addStroke(
                    GestureDescription.StrokeDescription(path, 0, 500)
                )
                .build(),
            null,
            null
        )
    }

    fun performRightClick(x: Float, y: Float) {
        dispatchTap(x, y, 50)
    }

    fun startDrag(x: Float, y: Float) {
        if (isDragging) stopDrag()

        isDragging = true
        stopRequested = false
        segmentInFlight = true

        pendingX = null
        pendingY = null
        currentStroke = null

        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 0.1f, y)
        }

        // 시작 제스처의 실제 끝점과 다음 제스처의 시작점을 맞춤
        dragX = x + 0.1f
        dragY = y

        val stroke = GestureDescription.StrokeDescription(
            path,
            0,
            50,
            true
        )

        val gesture = GestureDescription.Builder()
            .addStroke(stroke)
            .build()

        val accepted = dispatchGesture(
            gesture,
            object : GestureResultCallback() {

                override fun onCompleted(
                    gestureDescription: GestureDescription?
                ) {
                    currentStroke = stroke
                    segmentInFlight = false
                    dispatchNextSegment()
                }

                override fun onCancelled(
                    gestureDescription: GestureDescription?
                ) {
                    resetDrag()
                }
            },
            null
        )

        if (!accepted) resetDrag()
    }

    fun performDragTo(x: Float, y: Float) {
        if (!isDragging || stopRequested) return

        pendingX = x
        pendingY = y

        if (!segmentInFlight) {
            dispatchNextSegment()
        }
    }

    fun stopDrag() {
        if (!isDragging) return

        stopRequested = true

        if (!segmentInFlight) {
            dispatchNextSegment()
        }
    }

    private fun dispatchNextSegment() {
        if (!isDragging || segmentInFlight) return

        if (pendingX == null && !stopRequested) return

        val previousStroke = currentStroke ?: return

        val targetX = pendingX
        val targetY = pendingY
        val finishing = stopRequested

        val nextX = targetX ?: dragX
        val nextY = targetY ?: dragY

        pendingX = null
        pendingY = null

        // 움직임이 없고 아직 드래그 중이면 제스처를 추가하지 않음
        if (
            !finishing &&
            targetX != null &&
            targetY != null &&
            nextX == dragX &&
            nextY == dragY
        ) {
            return
        }

        val path = Path().apply {
            moveTo(dragX, dragY)

            if (targetX == null || targetY == null) {
                lineTo(dragX + 0.1f, dragY)
            } else if (nextX == dragX && nextY == dragY) {
                lineTo(dragX + 0.1f, dragY)
            } else {
                lineTo(nextX, nextY)
            }
        }

        val nextStroke = try {
            previousStroke.continueStroke(
                path,
                0,
                50,
                !finishing
            )
        } catch (e: Exception) {
            resetDrag()
            return
        }

        segmentInFlight = true

        val gesture = GestureDescription.Builder()
            .addStroke(nextStroke)
            .build()

        val accepted = dispatchGesture(
            gesture,
            object : GestureResultCallback() {

                override fun onCompleted(
                    gestureDescription: GestureDescription?
                ) {
                    dragX = nextX
                    dragY = nextY
                    segmentInFlight = false

                    if (finishing) {
                        resetDrag()
                    } else {
                        currentStroke = nextStroke
                        dispatchNextSegment()
                    }
                }

                override fun onCancelled(
                    gestureDescription: GestureDescription?
                ) {
                    resetDrag()
                }
            },
            null
        )

        if (!accepted) resetDrag()
    }

    private fun resetDrag() {
        isDragging = false
        stopRequested = false
        segmentInFlight = false
        currentStroke = null
        pendingX = null
        pendingY = null
    }

    fun performSwipe(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        duration: Long = 100
    ) {
        val path = Path().apply {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }

        dispatchGesture(
            GestureDescription.Builder()
                .addStroke(
                    GestureDescription.StrokeDescription(path, 0, duration)
                )
                .build(),
            null,
            null
        )
    }

    private fun dispatchTap(
        x: Float,
        y: Float,
        duration: Long
    ) {
        val path = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y)
        }

        dispatchGesture(
            GestureDescription.Builder()
                .addStroke(
                    GestureDescription.StrokeDescription(path, 0, duration)
                )
                .build(),
            null,
            null
        )
    }

    override fun onDestroy() {
        resetDrag()

        if (instance === this) {
            instance = null
        }

        super.onDestroy()
    }

    companion object {
        var instance: TouchPadAccessibilityService? = null
            private set
    }
}
