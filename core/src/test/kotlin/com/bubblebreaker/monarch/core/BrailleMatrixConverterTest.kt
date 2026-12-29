package com.bubblebreaker.monarch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BrailleMatrixConverterTest {

    private fun emptyBoard(): MutableList<MutableList<BubbleColor?>> =
        MutableList(10) { MutableList<BubbleColor?>(11) { null } }

    @Test
    fun convertsCellsDividersHiddenAndDots78To40x96Matrix() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        board[0][0] = BubbleColor.BLUE // ⠃ = dots 1-2
        board[0][1] = BubbleColor.BLUE // selected cluster -> dots 1-2-7-8
        board[0][2] = BubbleColor.RED  // will be hidden under Blue filter -> ⠠ (dot 6)
        engine.loadBoard(board)
        engine.selectAt(0, 0)

        val frame = BrailleRenderer().render(engine, activeFilter = BubbleColor.BLUE)
        val matrix = BrailleMatrixConverter.toPinMatrix(frame, showCursorDot = false)

        assertEquals(40, matrix.size)
        assertEquals(96, matrix[0].size)

        // Cell (0,0) = Blue + Dots 7 & 8 (bits 0x01, 0x02, 0x40, 0x80)
        assertEquals(1.toByte(), matrix[0][0]) // Dot 1
        assertEquals(1.toByte(), matrix[1][0]) // Dot 2
        assertEquals(0.toByte(), matrix[2][0]) // Dot 3
        assertEquals(0.toByte(), matrix[0][1]) // Dot 4
        assertEquals(0.toByte(), matrix[1][1]) // Dot 5
        assertEquals(0.toByte(), matrix[2][1]) // Dot 6
        assertEquals(1.toByte(), matrix[3][0]) // Dot 7
        assertEquals(1.toByte(), matrix[3][1]) // Dot 8
        // Inter-cell spacing col 2 stays 0
        for (pr in 0..3) {
            assertEquals(0.toByte(), matrix[pr][2])
        }

        // Cell (0,1) = divider ⠸ (dots 4-5-6 -> col offset 3)
        assertEquals(0.toByte(), matrix[0][3])
        assertEquals(0.toByte(), matrix[1][3])
        assertEquals(0.toByte(), matrix[2][3])
        assertEquals(1.toByte(), matrix[0][4]) // Dot 4
        assertEquals(1.toByte(), matrix[1][4]) // Dot 5
        assertEquals(1.toByte(), matrix[2][4]) // Dot 6
        assertEquals(0.toByte(), matrix[3][3])
        assertEquals(0.toByte(), matrix[3][4])

        // Board col 2 -> displayCol 4 -> pin col 12: hidden placeholder ⠠ (dot 6)
        assertEquals(0.toByte(), matrix[0][12])
        assertEquals(0.toByte(), matrix[1][12])
        assertEquals(0.toByte(), matrix[2][12])
        assertEquals(0.toByte(), matrix[0][13])
        assertEquals(0.toByte(), matrix[1][13])
        assertEquals(1.toByte(), matrix[2][13]) // Dot 6
    }

    @Test
    fun showCursorDotRaisesDot8AtCursorCell() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        engine.loadBoard(board)
        engine.moveCursor(2, 3) // displayRow=2, displayCol=6 -> pin (8..11, 18..20)

        val frame = BrailleRenderer().render(engine, activeFilter = null)
        val matrix = BrailleMatrixConverter.toPinMatrix(frame, showCursorDot = true)
        assertEquals(1.toByte(), matrix[2 * 4 + 3][6 * 3 + 1])
    }

    @Test
    fun jsonMatchesExpectedDotsMatrixSchema() {
        val small = arrayOf(
            byteArrayOf(1, 0, 1),
            byteArrayOf(0, 1, 0)
        )
        assertEquals("{\"a\":[[1,0,1],[0,1,0]],\"b\":3,\"c\":2}", BrailleMatrixConverter.toDotsMatrixJson(small))

        val engine = GameEngine(random = Random(1))
        val frame = BrailleRenderer().render(engine, null)
        val json = BrailleMatrixConverter.toDotsMatrixJson(BrailleMatrixConverter.toPinMatrix(frame))
        assertTrue(json.startsWith("{\"a\":[["))
        assertTrue(json.endsWith("]],\"b\":96,\"c\":40}"))
    }

    @Test
    fun pinPointToCellMapsCornersAndMidpoints() {
        assertEquals(0 to 0, BrailleMatrixConverter.pinPointToCell(0, 0))
        assertEquals(0 to 0, BrailleMatrixConverter.pinPointToCell(2, 3))
        assertEquals(1 to 1, BrailleMatrixConverter.pinPointToCell(3, 4))
        assertEquals(9 to 31, BrailleMatrixConverter.pinPointToCell(95, 39))
        // Clamps out-of-range coordinates safely
        assertEquals(0 to 0, BrailleMatrixConverter.pinPointToCell(-5, -2))
        assertEquals(9 to 31, BrailleMatrixConverter.pinPointToCell(120, 60))
    }
}
