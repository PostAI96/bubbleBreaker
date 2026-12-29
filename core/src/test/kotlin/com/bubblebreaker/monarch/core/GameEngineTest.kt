package com.bubblebreaker.monarch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameEngineTest {

    private fun emptyBoard(rows: Int = 10, cols: Int = 11): MutableList<MutableList<BubbleColor?>> =
        MutableList(rows) { MutableList<BubbleColor?>(cols) { null } }

    @Test
    fun gridPresetsHaveExpectedDimensionsAndDefaultViewport() {
        val monarch = GameEngine(initialPreset = GridPreset.MONARCH_NATIVE, random = Random(1))
        assertEquals(10, monarch.rows)
        assertEquals(11, monarch.cols)
        assertEquals(0, monarch.viewportTop)

        val classic = GameEngine(initialPreset = GridPreset.CLASSIC_POCKET_PC, random = Random(1))
        assertEquals(12, classic.rows)
        assertEquals(11, classic.cols)
        assertEquals(0, classic.viewportTop) // 1-indexed rows 1..10
        assertEquals(CellPos(0, 0), classic.cursor)
    }

    @Test
    fun scoringFormulaMatchesSpec() {
        val engine = GameEngine(random = Random(42))
        assertEquals(0, engine.calculatePoints(0))
        assertEquals(0, engine.calculatePoints(1))
        assertEquals(2, engine.calculatePoints(2))
        assertEquals(20, engine.calculatePoints(5))
        assertEquals(42, engine.calculatePoints(7))
        assertEquals(90, engine.calculatePoints(10))
    }

    @Test
    fun floodFillIsOrthogonalOnlyAndRejectsSingletons() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        // L-shape of Blue
        board[9][0] = BubbleColor.BLUE
        board[9][1] = BubbleColor.BLUE
        board[8][0] = BubbleColor.BLUE
        // Diagonal Blue should NOT be included
        board[7][1] = BubbleColor.BLUE
        // Isolated Red singleton
        board[5][5] = BubbleColor.RED
        engine.loadBoard(board)

        val cluster = engine.findCluster(9, 0)
        assertEquals(3, cluster.size)
        assertTrue(CellPos(9, 0) in cluster)
        assertTrue(CellPos(9, 1) in cluster)
        assertTrue(CellPos(8, 0) in cluster)
        assertFalse(CellPos(7, 1) in cluster)

        val single = engine.selectAt(5, 5)
        assertEquals(SelectionResult.NoMatch, single)
        assertTrue(engine.selectedCluster.isEmpty())

        val multi = engine.selectAt(9, 0)
        assertTrue(multi is SelectionResult.Highlighted)
        multi as SelectionResult.Highlighted
        assertEquals(BubbleColor.BLUE, multi.color)
        assertEquals(3, multi.cluster.size)
        assertEquals(6, multi.points)
    }

    @Test
    fun standardModeDropsDownAndCollapsesEmptyColumnsRight() {
        val engine = GameEngine(initialMode = GameMode.STANDARD, random = Random(1))
        val board = emptyBoard()
        // Col 8: Green above two Reds (Red pair will be popped leaving Green to fall)
        board[7][8] = BubbleColor.GREEN
        board[8][8] = BubbleColor.RED
        board[9][8] = BubbleColor.RED
        // Col 9: Yellow pair to clear later; Col 10: Purple single
        board[8][9] = BubbleColor.YELLOW
        board[9][9] = BubbleColor.YELLOW
        board[9][10] = BubbleColor.PURPLE
        // Col 7: Blue single that should slide right when Col 9 is emptied
        board[9][7] = BubbleColor.BLUE
        engine.loadBoard(board)

        engine.selectAt(8, 8)
        val firstPop = engine.popSelected()
        assertTrue(firstPop.popped)
        assertEquals(2, firstPop.pointsAwarded)
        assertFalse(firstPop.columnsShifted)
        assertEquals(BubbleColor.GREEN, engine.getCell(9, 8))
        assertNull(engine.getCell(7, 8))

        // Clear column 9 entirely -> columns 7 and 8 collapse right to 8 and 9
        engine.selectAt(9, 9)
        val secondPop = engine.popSelected()
        assertTrue(secondPop.popped)
        assertTrue(secondPop.columnsShifted)
        assertEquals(BubbleColor.PURPLE, engine.getCell(9, 10))
        assertEquals(BubbleColor.GREEN, engine.getCell(9, 9))
        assertEquals(BubbleColor.BLUE, engine.getCell(9, 8))
        assertNull(engine.getCell(9, 7))
        assertTrue(secondPop.gameOver)
        assertFalse(secondPop.boardCleared)
    }

    @Test
    fun continuousModeReplenishesEmptyColumnsOnTheLeft() {
        val engine = GameEngine(initialMode = GameMode.CONTINUOUS, random = Random(7))
        val board = emptyBoard()
        // Col 8: Green bubble to verify right-collapse when col 9 empties
        board[9][8] = BubbleColor.GREEN
        // Col 9: pair of Blues (clearing it empties col 9)
        board[8][9] = BubbleColor.BLUE
        board[9][9] = BubbleColor.BLUE
        // Col 10: Red anchor
        board[9][10] = BubbleColor.RED
        engine.loadBoard(board)

        engine.selectAt(9, 9)
        val result = engine.popSelected()
        assertTrue(result.popped)
        assertTrue(result.columnsShifted)
        assertEquals(BubbleColor.RED, engine.getCell(9, 10))
        assertEquals(BubbleColor.GREEN, engine.getCell(9, 9))
        // Empty columns on the left (0..8) should be replenished with random bubbles
        for (c in 0..8) {
            assertNotNull("Expected column $c to be replenished", engine.getCell(9, c))
        }
    }

    @Test
    fun shifterModeShiftsDownAndRightWithNoFloatingBubbles() {
        val engine = GameEngine(initialMode = GameMode.SHIFTER, random = Random(3))
        val board = emptyBoard()
        // Row 9: R at 8, G G at 9..10 (popping G G pulls R right into col 10)
        // Row 8: P at 8, Y at 9 (popping G G drops Y to row 9 col 9, and shifts P right)
        board[8][8] = BubbleColor.PURPLE
        board[8][9] = BubbleColor.YELLOW
        board[9][8] = BubbleColor.RED
        board[9][9] = BubbleColor.GREEN
        board[9][10] = BubbleColor.GREEN
        engine.loadBoard(board)

        engine.selectAt(9, 9)
        val result = engine.popSelected()
        assertTrue(result.popped)
        assertTrue(result.columnsShifted)

        // Row 9 should have RED, YELLOW packed right -> cols 9 and 10
        assertEquals(BubbleColor.RED, engine.getCell(9, 9))
        assertEquals(BubbleColor.YELLOW, engine.getCell(9, 10))
        assertNull(engine.getCell(9, 8))

        // Row 8 should have PURPLE shifted right -> col 10 (no floating bubble above empty!)
        assertEquals(BubbleColor.PURPLE, engine.getCell(8, 10))
        assertNull(engine.getCell(8, 9))
        assertNull(engine.getCell(8, 8))
    }

    @Test
    fun megaShiftModeShiftsDownRightAndReplenishesLeft() {
        val engine = GameEngine(initialMode = GameMode.MEGASHIFT, random = Random(99))
        val board = emptyBoard()
        board[9][9] = BubbleColor.BLUE
        board[9][10] = BubbleColor.BLUE
        board[8][9] = BubbleColor.RED
        engine.loadBoard(board)

        engine.selectAt(9, 9)
        val result = engine.popSelected()
        assertTrue(result.popped)
        assertEquals(BubbleColor.RED, engine.getCell(9, 10))
        for (c in 0..9) {
            assertNotNull("Expected column $c to be replenished in MegaShift", engine.getCell(9, c))
        }
    }

    @Test
    fun undoRestoresAfterPopAndAfterReset() {
        val engine = GameEngine(initialMode = GameMode.STANDARD, random = Random(12))
        val board = emptyBoard()
        board[9][0] = BubbleColor.RED
        board[9][1] = BubbleColor.RED
        board[9][2] = BubbleColor.GREEN
        engine.loadBoard(board, initialScore = 100)

        assertFalse(engine.undo())

        // Pop the pair of Reds
        engine.selectAt(9, 0)
        engine.popSelected()
        assertEquals(102, engine.score)
        assertEquals(1, engine.undoDepth)

        // Reset board with saveUndo = true (Dot 7 behavior)
        engine.newBoard(saveUndo = true)
        assertEquals(0, engine.score)
        assertEquals(2, engine.undoDepth)

        // First undo restores post-pop state
        assertTrue(engine.undo())
        assertEquals(102, engine.score)
        assertEquals(BubbleColor.GREEN, engine.getCell(9, 10))
        assertNull(engine.getCell(9, 0))

        // Second undo restores pre-pop state
        assertTrue(engine.undo())
        assertEquals(100, engine.score)
        assertEquals(BubbleColor.RED, engine.getCell(9, 0))
        assertEquals(BubbleColor.RED, engine.getCell(9, 1))
        assertEquals(BubbleColor.GREEN, engine.getCell(9, 2))
        assertFalse(engine.canUndo)
    }

    @Test
    fun classicViewportAutoPansAtTopAndBottomEdges() {
        val engine = GameEngine(initialPreset = GridPreset.CLASSIC_POCKET_PC, random = Random(5))
        assertEquals(0, engine.viewportTop)
        assertEquals(CellPos(0, 0), engine.cursor)

        // Move down to row 9 (1-indexed row 10) -> stays at top (0..9)
        engine.moveCursor(9, 0)
        assertEquals(CellPos(9, 0), engine.cursor)
        assertEquals(0, engine.viewportTop)

        // Move down to row 10 (1-indexed row 11) -> pans to bottom (2..11)
        engine.moveCursor(1, 0)
        assertEquals(CellPos(10, 0), engine.cursor)
        assertEquals(2, engine.viewportTop)

        // Move down to row 11 (1-indexed row 12) -> stays at bottom
        engine.moveCursor(1, 0)
        assertEquals(CellPos(11, 0), engine.cursor)
        assertEquals(2, engine.viewportTop)

        // Move up to row 2 (1-indexed row 3) -> still within 2..11
        engine.moveCursor(-9, 0)
        assertEquals(CellPos(2, 0), engine.cursor)
        assertEquals(2, engine.viewportTop)

        // Move up to row 1 (1-indexed row 2) -> pans back to top (0..9)
        engine.moveCursor(-1, 0)
        assertEquals(CellPos(1, 0), engine.cursor)
        assertEquals(0, engine.viewportTop)

        // Move up to row 0 (1-indexed row 1) -> stays at top
        engine.moveCursor(-1, 0)
        assertEquals(CellPos(0, 0), engine.cursor)
        assertEquals(0, engine.viewportTop)
    }

    @Test
    fun boardClearIsDetected() {
        val engine = GameEngine(initialMode = GameMode.STANDARD, random = Random(1))
        val board = emptyBoard()
        board[9][4] = BubbleColor.PURPLE
        board[9][5] = BubbleColor.PURPLE
        engine.loadBoard(board)

        engine.selectAt(9, 4)
        val result = engine.popSelected()
        assertTrue(result.popped)
        assertTrue(result.boardCleared)
        assertTrue(result.gameOver)
    }
}
