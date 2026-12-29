package com.bubblebreaker.monarch.core

object BrailleMatrixConverter {
    const val PIN_ROWS = 40
    const val PIN_COLS = 96
    const val PINS_PER_CELL_ROW = 4
    const val PINS_PER_CELL_COL = 3

    fun toPinMatrix(
        frame: BrailleFrame,
        showCursorDot: Boolean = false
    ): Array<ByteArray> {
        val matrix = Array(PIN_ROWS) { ByteArray(PIN_COLS) }

        for (row in 0 until BrailleRenderer.LINES) {
            val line = frame.brailleLines[row]
            val pr = row * PINS_PER_CELL_ROW
            for (col in 0 until BrailleRenderer.WIDTH) {
                val mask = (line[col].code - 0x2800).coerceIn(0, 0xFF)
                val pc = col * PINS_PER_CELL_COL

                if ((mask and 0x01) != 0) matrix[pr + 0][pc + 0] = 1 // Dot 1
                if ((mask and 0x02) != 0) matrix[pr + 1][pc + 0] = 1 // Dot 2
                if ((mask and 0x04) != 0) matrix[pr + 2][pc + 0] = 1 // Dot 3
                if ((mask and 0x08) != 0) matrix[pr + 0][pc + 1] = 1 // Dot 4
                if ((mask and 0x10) != 0) matrix[pr + 1][pc + 1] = 1 // Dot 5
                if ((mask and 0x20) != 0) matrix[pr + 2][pc + 1] = 1 // Dot 6
                if ((mask and 0x40) != 0) matrix[pr + 3][pc + 0] = 1 // Dot 7
                if ((mask and 0x80) != 0) matrix[pr + 3][pc + 1] = 1 // Dot 8
                // pc + 2 remains 0 for inter-cell spacing
            }
        }

        if (showCursorDot) {
            val cr = frame.cursorDisplayRow * PINS_PER_CELL_ROW + 3
            val cc = frame.cursorDisplayCol * PINS_PER_CELL_COL + 1
            if (cr in 0 until PIN_ROWS && cc in 0 until PIN_COLS) {
                matrix[cr][cc] = 1
            }
        }

        return matrix
    }

    fun toDotsMatrixJson(matrix: Array<ByteArray>): String {
        val rows = matrix.size
        val cols = if (rows > 0) matrix[0].size else 0
        val sb = StringBuilder(rows * cols * 2 + 64)
        sb.append("{\"a\":[")
        for (r in 0 until rows) {
            if (r > 0) sb.append(',')
            sb.append('[')
            val rowArr = matrix[r]
            for (c in 0 until rowArr.size) {
                if (c > 0) sb.append(',')
                sb.append(if (rowArr[c].toInt() != 0) '1' else '0')
            }
            sb.append(']')
        }
        sb.append("],\"b\":")
        sb.append(cols)
        sb.append(",\"c\":")
        sb.append(rows)
        sb.append('}')
        return sb.toString()
    }

    fun pinPointToCell(x: Int, y: Int): Pair<Int, Int> {
        val displayRow = (y / PINS_PER_CELL_ROW).coerceIn(0, BrailleRenderer.LINES - 1)
        val displayCol = (x / PINS_PER_CELL_COL).coerceIn(0, BrailleRenderer.WIDTH - 1)
        return displayRow to displayCol
    }
}
