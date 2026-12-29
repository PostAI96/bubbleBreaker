package com.bubblebreaker.monarch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BrailleRendererTest {

    private fun emptyBoard(): MutableList<MutableList<BubbleColor?>> =
        MutableList(10) { MutableList<BubbleColor?>(11) { null } }

    @Test
    fun frameIsAlways10x32UnicodeBrailleWithDividersAndSpacer() {
        val engine = GameEngine(random = Random(42))
        val renderer = BrailleRenderer()

        val filters = listOf(null) + BubbleColor.entries
        for (mode in GameMode.entries) {
            engine.setMode(mode, saveUndo = false)
            for (filter in filters) {
                val frame = renderer.render(engine, filter)
                assertEquals(10, frame.brailleLines.size)
                assertEquals(10, frame.hudPlainLines.size)
                for (row in 0 until 10) {
                    val line = frame.brailleLines[row]
                    assertEquals("Line $row length must be 32", 32, line.length)
                    // Every character must be Unicode Braille U+2800..U+28FF
                    for (col in 0 until 32) {
                        val ch = line[col]
                        assertTrue(
                            "Expected Unicode Braille at ($row,$col), got U+${ch.code.toString(16)}",
                            ch in '\u2800'..'\u28FF'
                        )
                    }
                    // Dividers at odd indices 1..21 even during color filter
                    for (col in 1..21 step 2) {
                        assertEquals(BrailleRenderer.BRAILLE_DIVIDER, line[col])
                    }
                    // Blank spacer at col 22
                    assertEquals(BrailleRenderer.BRAILLE_BLANK, line[22])
                }
            }
        }
    }

    @Test
    fun hiddenBubblesAndEmptyCellsAndSelectionDots78RenderProperly() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        board[0][0] = BubbleColor.RED
        board[0][1] = BubbleColor.RED
        board[0][2] = BubbleColor.BLUE
        // [0][3] is empty
        engine.loadBoard(board, initialScore = 1420)
        engine.selectAt(0, 0)

        val renderer = BrailleRenderer()

        // No filter: Red pair underlined with dots 7 & 8, Blue normal, Empty blank
        val normal = renderer.render(engine, null)
        val expectedSelectedRed = (BubbleColor.RED.brailleChar.code or BrailleRenderer.DOTS_7_8_MASK).toChar()
        assertEquals(expectedSelectedRed, normal.brailleLines[0][0])
        assertEquals(expectedSelectedRed, normal.brailleLines[0][2])
        assertEquals(BubbleColor.BLUE.brailleChar, normal.brailleLines[0][4])
        assertEquals(BrailleRenderer.BRAILLE_BLANK, normal.brailleLines[0][6])

        // Red filter: Blue becomes hidden placeholder ⠠, empty stays ⠀, dividers stay ⠸
        val filtered = renderer.render(engine, BubbleColor.RED)
        assertEquals(expectedSelectedRed, filtered.brailleLines[0][0])
        assertEquals(BrailleRenderer.BRAILLE_HIDDEN, filtered.brailleLines[0][4])
        assertEquals(BrailleRenderer.BRAILLE_BLANK, filtered.brailleLines[0][6])
        assertEquals(BrailleRenderer.BRAILLE_DIVIDER, filtered.brailleLines[0][5])
    }

    @Test
    fun hudPlainLinesMatchSpecification() {
        val engine = GameEngine(initialMode = GameMode.STANDARD, random = Random(1))
        val board = emptyBoard()
        board[0][0] = BubbleColor.GREEN
        board[0][1] = BubbleColor.GREEN
        board[0][2] = BubbleColor.GREEN
        board[1][0] = BubbleColor.GREEN
        board[1][1] = BubbleColor.GREEN
        engine.loadBoard(board, initialScore = 1420)
        engine.selectAt(0, 0)

        val renderer = BrailleRenderer()
        val frame = renderer.render(engine, BubbleColor.RED)
        assertEquals("SCORE:", frame.hudPlainLines[0])
        assertEquals("1,420", frame.hudPlainLines[1])
        assertEquals("", frame.hudPlainLines[2])
        assertEquals("GRP:", frame.hudPlainLines[3])
        assertEquals("5 (+20)", frame.hudPlainLines[4])
        assertEquals("FLT: 4-R", frame.hudPlainLines[5])
        assertEquals("", frame.hudPlainLines[6])
        assertEquals("MODE:", frame.hudPlainLines[7])
        assertEquals("Std", frame.hudPlainLines[8])
        assertEquals("[UNDO]", frame.hudPlainLines[9])

        val allFilterFrame = renderer.render(engine, null)
        assertEquals("FLT: ALL", allFilterFrame.hudPlainLines[5])
    }

    @Test
    fun hugeScoresAndLargeGroupsStillClampToExactWidth32() {
        val engine = GameEngine(random = Random(1))
        val board = MutableList(10) { MutableList<BubbleColor?>(11) { BubbleColor.BLUE } }
        engine.loadBoard(board, initialScore = 999_999_999)
        engine.selectAt(0, 0) // 110 bubbles, 11990 points

        val frame = BrailleRenderer().render(engine, null)
        assertEquals(10, frame.brailleLines.size)
        for (line in frame.brailleLines) {
            assertEquals(32, line.length)
        }
        assertTrue(frame.hudPlainLines[1].length <= 9)
        assertTrue(frame.hudPlainLines[4].length <= 9)
    }
}
