package com.bubblebreaker.monarch.core

import java.text.NumberFormat
import java.util.Locale

data class BrailleFrame(
    val brailleLines: List<String>,
    val hudPlainLines: List<String>,
    val cursorDisplayRow: Int,
    val cursorDisplayCol: Int,
    val viewportTop: Int
) {
    fun toMultilineString(): String = brailleLines.joinToString("\n")
}

class BrailleRenderer {

    fun render(engine: GameEngine, activeFilter: BubbleColor? = null): BrailleFrame {
        val hudPlainLines = buildHudLines(engine, activeFilter)
        val brailleLines = ArrayList<String>(LINES)

        for (displayRow in 0 until LINES) {
            val boardRow = engine.viewportTop + displayRow
            val line = StringBuilder(WIDTH)

            // Columns 0..21: 11 board columns x 2 cells ([cell][divider])
            for (c in 0 until 11) {
                val color = engine.getCell(boardRow, c)
                var cellChar = when {
                    color == null -> BRAILLE_BLANK
                    activeFilter != null && color != activeFilter -> BRAILLE_HIDDEN
                    else -> color.brailleChar
                }
                if (CellPos(boardRow, c) in engine.selectedCluster) {
                    cellChar = (cellChar.code or DOTS_7_8_MASK).toChar()
                }
                line.append(cellChar)
                line.append(BRAILLE_DIVIDER)
            }

            // Column 22: blank spacer
            line.append(BRAILLE_BLANK)

            // Columns 23..31: 9-cell HUD translated 1-to-1 to Unicode Braille
            val paddedHud = hudPlainLines[displayRow].take(HUD_WIDTH).padEnd(HUD_WIDTH, ' ')
            for (ch in paddedHud) {
                line.append(charToBraille(ch))
            }

            brailleLines.add(line.toString())
        }

        val cursorDisplayRow = (engine.cursor.row - engine.viewportTop).coerceIn(0, LINES - 1)
        val cursorDisplayCol = (engine.cursor.col * 2).coerceIn(0, GRID_COLS - 2)

        return BrailleFrame(
            brailleLines = brailleLines,
            hudPlainLines = hudPlainLines,
            cursorDisplayRow = cursorDisplayRow,
            cursorDisplayCol = cursorDisplayCol,
            viewportTop = engine.viewportTop
        )
    }

    private fun buildHudLines(engine: GameEngine, activeFilter: BubbleColor?): List<String> {
        val scoreStr = formatScore(engine.score)
        val groupStr = formatGroup(engine.selectedCluster.size, engine.selectedPoints)
        val filterStr = if (activeFilter == null) {
            "FLT: ALL"
        } else {
            "FLT: ${activeFilter.filterDot}-${activeFilter.code}"
        }

        return listOf(
            "SCORE:",               // Line 01
            scoreStr,               // Line 02
            "",                     // Line 03
            "GRP:",                 // Line 04
            groupStr,               // Line 05
            filterStr,              // Line 06
            "",                     // Line 07
            "MODE:",                // Line 08
            engine.mode.hudLabel,   // Line 09
            "[UNDO]"                // Line 10
        )
    }

    private fun formatScore(score: Int): String {
        val formatted = NUMBER_FORMAT.format(score)
        return if (formatted.length <= HUD_WIDTH) formatted else score.toString().take(HUD_WIDTH)
    }

    private fun formatGroup(size: Int, points: Int): String {
        if (size <= 0) return "--"
        val primary = "$size (+$points)"
        if (primary.length <= HUD_WIDTH) return primary
        val compact = "$size +$points"
        if (compact.length <= HUD_WIDTH) return compact
        val tighter = "$size+$points"
        return tighter.take(HUD_WIDTH)
    }

    companion object {
        const val LINES = 10
        const val WIDTH = 32
        const val GRID_COLS = 22
        const val SPACER_COL = 22
        const val HUD_START_COL = 23
        const val HUD_WIDTH = 9

        const val BRAILLE_BLANK = '\u2800'    // ⠀
        const val BRAILLE_HIDDEN = '\u2820'   // ⠠ (dot 6 placeholder)
        const val BRAILLE_DIVIDER = '\u2838'  // ⠸ (dots 4-5-6)
        const val DOTS_7_8_MASK = 0x00C0      // dots 7 & 8

        private val NUMBER_FORMAT: NumberFormat = NumberFormat.getIntegerInstance(Locale.US)

        private val COMPUTER_BRAILLE_MAP: Map<Char, Char> = mapOf(
            // Letters (standard 6-dot braille)
            'a' to '\u2801', 'b' to '\u2803', 'c' to '\u2809', 'd' to '\u2819', 'e' to '\u2811',
            'f' to '\u280B', 'g' to '\u281B', 'h' to '\u2813', 'i' to '\u280A', 'j' to '\u281A',
            'k' to '\u2805', 'l' to '\u2807', 'm' to '\u280D', 'n' to '\u281D', 'o' to '\u2815',
            'p' to '\u280F', 'q' to '\u281F', 'r' to '\u2817', 's' to '\u280E', 't' to '\u281E',
            'u' to '\u2825', 'v' to '\u2827', 'w' to '\u283A', 'x' to '\u282D', 'y' to '\u283D',
            'z' to '\u2835',
            // Digits (lowered Computer Braille / Nemeth-style)
            '1' to '\u2802', '2' to '\u2806', '3' to '\u2812', '4' to '\u2832', '5' to '\u2822',
            '6' to '\u2816', '7' to '\u2836', '8' to '\u2826', '9' to '\u2814', '0' to '\u2834',
            // Punctuation
            ' ' to '\u2800', ':' to '\u2831', ',' to '\u2820', '+' to '\u282C', '-' to '\u2824',
            '(' to '\u2837', ')' to '\u283E', '[' to '\u282A', ']' to '\u283B'
        )

        fun charToBraille(ch: Char): Char {
            if (ch in '\u2800'..'\u28FF') return ch
            return COMPUTER_BRAILLE_MAP[ch.lowercaseChar()] ?: BRAILLE_BLANK
        }
    }
}
