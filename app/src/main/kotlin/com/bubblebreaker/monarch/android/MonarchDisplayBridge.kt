package com.bubblebreaker.monarch.android

import com.bubblebreaker.monarch.core.BrailleFrame
import com.bubblebreaker.monarch.core.BrailleMatrixConverter

/**
 * Abstraction for pushing 10x32 Unicode Braille frames to the APH Monarch display surface.
 */
interface MonarchDisplayBridge {
    fun renderFrame(frame: BrailleFrame)
}

class MonarchSelfBraillingBridge(
    private val brailleView: MonarchBrailleView,
    private val selfBraillingClient: SelfBraillingClient,
    private val hasSelectionProvider: () -> Boolean,
    private val showCursorPinProvider: () -> Boolean
) : MonarchDisplayBridge {

    override fun renderFrame(frame: BrailleFrame) {
        brailleView.updateFrame(frame)
        val matrix = BrailleMatrixConverter.toPinMatrix(
            frame = frame,
            showCursorDot = showCursorPinProvider() && !hasSelectionProvider()
        )
        val json = BrailleMatrixConverter.toDotsMatrixJson(matrix)
        selfBraillingClient.displayDots(json)
    }
}
