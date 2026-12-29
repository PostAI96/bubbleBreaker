package com.bubblebreaker.monarch.android

import android.view.KeyEvent

/**
 * Decodes simultaneous 8-dot Perkins home-row chords (F=1, D=2, S=3, J=4, K=5, L=6, A=7, ;=8)
 * and direct Unicode Braille characters (U+2800..U+28FF) without conflicting with KeySoft
 * letter commands (b, g, p, r, y, e, u, m, v) or digit keys (1..8).
 */
class BrailleChordDecoder {

    private val activeKeyCodes = HashSet<Int>()
    private var accumulatedMask = 0

    fun isPerkinsKey(keyCode: Int): Boolean = keyCode in PERKINS_KEY_TO_BIT

    fun onKeyDown(keyCode: Int): Boolean {
        val bit = PERKINS_KEY_TO_BIT[keyCode] ?: return false
        activeKeyCodes.add(keyCode)
        accumulatedMask = accumulatedMask or bit
        return true
    }

    /**
     * Returns the completed chord bitmask when all held Perkins keys have been released,
     * or null if keys are still held or the keyCode is not a Perkins dot key.
     */
    fun onKeyUp(keyCode: Int): Int? {
        if (keyCode !in PERKINS_KEY_TO_BIT) return null
        activeKeyCodes.remove(keyCode)
        if (activeKeyCodes.isEmpty() && accumulatedMask != 0) {
            val mask = accumulatedMask
            accumulatedMask = 0
            return mask
        }
        return null
    }

    fun reset() {
        activeKeyCodes.clear()
        accumulatedMask = 0
    }

    companion object {
        private val PERKINS_KEY_TO_BIT: Map<Int, Int> = mapOf(
            KeyEvent.KEYCODE_F to 0x01,         // Dot 1
            KeyEvent.KEYCODE_D to 0x02,         // Dot 2
            KeyEvent.KEYCODE_S to 0x04,         // Dot 3
            KeyEvent.KEYCODE_J to 0x08,         // Dot 4
            KeyEvent.KEYCODE_K to 0x10,         // Dot 5
            KeyEvent.KEYCODE_L to 0x20,         // Dot 6
            KeyEvent.KEYCODE_A to 0x40,         // Dot 7
            KeyEvent.KEYCODE_SEMICOLON to 0x80  // Dot 8
        )

        fun extractBrailleDotMask(ch: Char): Int? {
            if (ch !in '\u2801'..'\u28FF') return null
            return ch.code - 0x2800
        }
    }
}
