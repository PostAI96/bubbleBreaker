package com.bubblebreaker.monarch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class InputControllerTest {

    private fun emptyBoard(): MutableList<MutableList<BubbleColor?>> =
        MutableList(10) { MutableList<BubbleColor?>(11) { null } }

    @Test
    fun singleDotsToggleFiltersClearAndResetWithUndoRecovery() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        board[9][0] = BubbleColor.BLUE
        board[9][1] = BubbleColor.BLUE
        engine.loadBoard(board, initialScore = 50)
        val controller = InputController(engine)

        // Dot 1 enables Blue filter, pressing again clears to All
        var events = controller.onSingleDot(1)
        assertEquals(BubbleColor.BLUE, controller.activeFilter)
        assertEquals(listOf(FeedbackEvent.Speak("Filter Blue")), events)

        events = controller.onSingleDot(1)
        assertNull(controller.activeFilter)
        assertEquals(listOf(FeedbackEvent.Speak("All colors")), events)

        // Dot 4 enables Red filter, Dot 6 clears it
        events = controller.onSingleDot(4)
        assertEquals(BubbleColor.RED, controller.activeFilter)
        assertEquals(listOf(FeedbackEvent.Speak("Filter Red")), events)

        events = controller.onSingleDot(6)
        assertNull(controller.activeFilter)
        assertEquals(listOf(FeedbackEvent.Speak("All colors")), events)

        // Dot 7 resets board and saves pre-reset snapshot for Undo
        events = controller.onSingleDot(7)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.GAME_OVER),
                FeedbackEvent.Speak("New board")
            ),
            events
        )
        assertEquals(0, engine.score)
        assertTrue(engine.canUndo)

        // Undo recovers exact pre-reset state
        events = controller.onUndo()
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.UNDO),
                FeedbackEvent.Speak("Undone")
            ),
            events
        )
        assertEquals(50, engine.score)
        assertEquals(BubbleColor.BLUE, engine.getCell(9, 0))
    }

    @Test
    fun letterChordsAndBackKeyControlFilters() {
        val engine = GameEngine(random = Random(1))
        val controller = InputController(engine)

        // b chord (1-2 = 0x03)
        controller.onDotChord(0x03)
        assertEquals(BubbleColor.BLUE, controller.activeFilter)

        // g letter
        controller.onLetterCommand('g')
        assertEquals(BubbleColor.GREEN, controller.activeFilter)

        // e chord (1-5 = 0x11) clears filter
        controller.onDotChord(InputController.CHORD_E)
        assertNull(controller.activeFilter)

        // r chord (1-2-3-5 = 0x17) then hardware Back clears filter
        controller.onDotChord(BubbleColor.RED.chordMask)
        assertEquals(BubbleColor.RED, controller.activeFilter)
        val (consumed, backEvents) = controller.onBackKey()
        assertTrue(consumed)
        assertNull(controller.activeFilter)
        assertEquals(listOf(FeedbackEvent.Speak("All colors")), backEvents)

        // Second Back with no filter or selection is not consumed
        val (consumedAgain, _) = controller.onBackKey()
        assertFalse(consumedAgain)
    }

    @Test
    fun spaceAnnouncesExactClusterDescriptionAndInvalidSingleton() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        // 7 connected Blue bubbles (42 points)
        board[9][0] = BubbleColor.BLUE
        board[9][1] = BubbleColor.BLUE
        board[9][2] = BubbleColor.BLUE
        board[9][3] = BubbleColor.BLUE
        board[8][0] = BubbleColor.BLUE
        board[8][1] = BubbleColor.BLUE
        board[8][2] = BubbleColor.BLUE
        // Singleton Red
        board[5][5] = BubbleColor.RED
        engine.loadBoard(board)
        val controller = InputController(engine)

        engine.moveCursor(9, 0)
        val highlight = controller.onSpace()
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.NAV),
                FeedbackEvent.Speak("Blue, group of 7, 42 points, row 10, column 1")
            ),
            highlight
        )

        val dpad = controller.onDpad(-4, 5) // (5,5)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.NAV),
                FeedbackEvent.Speak("Red, row 6, column 6")
            ),
            dpad
        )

        val invalid = controller.onSpace()
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.INVALID),
                FeedbackEvent.Speak("No match, row 6, column 6")
            ),
            invalid
        )

        // With CoordinateFormat.OFF, speech omits coordinates
        controller.settings = controller.settings.copy(coordinateFormat = CoordinateFormat.OFF)
        val colorOnly = controller.onDpad(0, 0)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.NAV),
                FeedbackEvent.Speak("Red")
            ),
            colorOnly
        )
    }

    @Test
    fun doubleTapDot8HighlightsThenPops() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        board[9][0] = BubbleColor.YELLOW
        board[9][1] = BubbleColor.YELLOW
        board[9][2] = BubbleColor.YELLOW
        board[9][3] = BubbleColor.GREEN
        engine.loadBoard(board)
        val controller = InputController(engine)

        engine.moveCursor(9, 0)
        val first = controller.onSingleDot(8)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.NAV),
                FeedbackEvent.Speak("Yellow, group of 3, 6 points, row 10, column 1")
            ),
            first
        )
        assertEquals(3, engine.selectedCluster.size)

        val second = controller.onSingleDot(8)
        assertTrue(second.contains(FeedbackEvent.PlaySound(SoundEffect.POP)))
        assertEquals(6, engine.score)
        assertTrue(engine.selectedCluster.isEmpty())
    }

    @Test
    fun capacitiveTouchHighlightsPopsPersistsFilterAndTriggersUndoHud() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        board[9][0] = BubbleColor.PURPLE
        board[9][1] = BubbleColor.PURPLE
        board[9][2] = BubbleColor.GREEN
        engine.loadBoard(board)
        val controller = InputController(engine)

        // Enable Purple filter
        controller.onSingleDot(3)
        assertEquals(BubbleColor.PURPLE, controller.activeFilter)

        // First tap on (9, col 0 -> displayCol 0) highlights cluster
        val tap1 = controller.onTouchCell(displayRow = 9, displayCol = 0)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.SELECT),
                FeedbackEvent.Speak("Purple, group of 2, 2 points, row 10, column 1")
            ),
            tap1
        )

        // Second tap on another cell in same cluster (boardCol 1 -> displayCol 2) pops it
        val tap2 = controller.onTouchCell(displayRow = 9, displayCol = 2)
        assertTrue(tap2.contains(FeedbackEvent.PlaySound(SoundEffect.POP)))
        assertEquals(2, engine.score)
        // Filter persists after pop!
        assertEquals(BubbleColor.PURPLE, controller.activeFilter)

        // Tap [UNDO] on HUD row 9, cols 23..31
        val undoTap = controller.onTouchCell(displayRow = 9, displayCol = 25)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.UNDO),
                FeedbackEvent.Speak("Undone")
            ),
            undoTap
        )
        assertEquals(0, engine.score)
        assertEquals(BubbleColor.PURPLE, engine.getCell(9, 0))
    }

    @Test
    fun imeInputSupportsBrailleCharsSpaceNewlineLettersAndUebWords() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        board[9][0] = BubbleColor.BLUE
        board[9][1] = BubbleColor.BLUE
        engine.loadBoard(board)
        val controller = InputController(engine)

        // Unicode Braille char for b (dots 1-2 = U+2803)
        controller.onImeInput("\u2803")
        assertEquals(BubbleColor.BLUE, controller.activeFilter)

        // UEB Grade 2 contraction "go" -> Green filter
        controller.onImeInput("go")
        assertEquals(BubbleColor.GREEN, controller.activeFilter)

        // UEB Grade 2 contraction "every" -> clear filter
        controller.onImeInput("every")
        assertNull(controller.activeFilter)

        // Single-letter "but" -> Blue filter, "a" -> dot 1 toggle off
        controller.onImeInput("but")
        assertEquals(BubbleColor.BLUE, controller.activeFilter)
        controller.onImeInput("a")
        assertNull(controller.activeFilter)

        // Space highlights and newline pops
        engine.moveCursor(9, 0)
        val sel = controller.onImeInput(" ")
        assertTrue(sel.contains(FeedbackEvent.PlaySound(SoundEffect.NAV)))
        val pop = controller.onImeInput("\n")
        assertTrue(pop.contains(FeedbackEvent.PlaySound(SoundEffect.POP)))
        assertEquals(2, engine.score)

        // "us" triggers undo
        val undo = controller.onImeInput("us")
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.UNDO),
                FeedbackEvent.Speak("Undone")
            ),
            undo
        )
        assertEquals(0, engine.score)
    }

    @Test
    fun poppingTenOrMoreBubblesEmitsBigPopAndSmallerEmitsPop() {
        val engine = GameEngine(random = Random(1))
        val board5 = emptyBoard()
        for (c in 0..4) {
            board5[9][c] = BubbleColor.GREEN
        }
        board5[9][5] = BubbleColor.RED
        engine.loadBoard(board5)
        val controller = InputController(engine)

        engine.moveCursor(9, 0)
        controller.onSpace()
        val pop5 = controller.onPopOrSelect()
        assertTrue(pop5.contains(FeedbackEvent.PlaySound(SoundEffect.POP)))
        assertFalse(pop5.contains(FeedbackEvent.PlaySound(SoundEffect.BIG_POP)))
        assertEquals(20, engine.score)

        val board10 = emptyBoard()
        for (c in 0..9) {
            board10[9][c] = BubbleColor.BLUE
        }
        board10[9][10] = BubbleColor.RED
        engine.loadBoard(board10)
        engine.moveCursor(9, 0)
        controller.onSpace()
        val pop10 = controller.onPopOrSelect()
        assertTrue(pop10.contains(FeedbackEvent.PlaySound(SoundEffect.BIG_POP)))
        assertEquals(90, engine.score)
    }

    @Test
    fun gameOverPlaysHighScoreFanfareOnlyOnNewHighScore() {
        val stats = StatsTracker(mapOf(GameMode.STANDARD to ModeStats(gamesPlayed = 1, totalScore = 100, highScore = 100)))
        val engine = GameEngine(random = Random(1))
        val controller = InputController(engine, stats = stats)

        // End game with score 2 (below high score 100) + leftover singleton -> GAME_OVER
        val lowBoard = emptyBoard()
        lowBoard[9][0] = BubbleColor.BLUE
        lowBoard[9][1] = BubbleColor.BLUE
        lowBoard[9][2] = BubbleColor.RED
        engine.loadBoard(lowBoard, initialScore = 0)
        engine.moveCursor(9, 0)
        controller.onSpace()
        val lowEnd = controller.onPopOrSelect()
        assertTrue(lowEnd.contains(FeedbackEvent.PlaySound(SoundEffect.GAME_OVER)))
        assertFalse(lowEnd.contains(FeedbackEvent.PlaySound(SoundEffect.BOARD_CLEAR)))

        // End game with score 150 (above high score 100) + leftover singleton -> BOARD_CLEAR (wav_highscore)
        val highBoard = emptyBoard()
        highBoard[9][0] = BubbleColor.BLUE
        highBoard[9][1] = BubbleColor.BLUE
        highBoard[9][2] = BubbleColor.RED
        engine.loadBoard(highBoard, initialScore = 148)
        engine.moveCursor(9, 0)
        controller.onSpace()
        val highEnd = controller.onPopOrSelect()
        assertTrue(highEnd.contains(FeedbackEvent.PlaySound(SoundEffect.BOARD_CLEAR)))
        assertTrue(highEnd.any { it is FeedbackEvent.Speak && it.text.startsWith("New High Score!") })
    }

    @Test
    fun boardCellTapWorksAcrossFullClassic12x11Grid() {
        val engine = GameEngine(initialPreset = GridPreset.CLASSIC_POCKET_PC, random = Random(1))
        val board = MutableList(12) { MutableList<BubbleColor?>(11) { null } }
        board[11][0] = BubbleColor.RED
        board[11][1] = BubbleColor.RED
        board[11][2] = BubbleColor.BLUE
        engine.loadBoard(board)
        val controller = InputController(engine)

        val tap1 = controller.onBoardCellTap(11, 0)
        assertTrue(tap1.contains(FeedbackEvent.PlaySound(SoundEffect.SELECT)))
        assertEquals(2, engine.selectedCluster.size)

        val tap2 = controller.onBoardCellTap(11, 1)
        assertTrue(tap2.contains(FeedbackEvent.PlaySound(SoundEffect.POP)))
        assertEquals(2, engine.score)
        assertEquals(BubbleColor.RED, controller.lastPoppedColor)
        assertEquals(setOf(CellPos(11, 0), CellPos(11, 1)), controller.lastPoppedCells)
    }

    @Test
    fun dot7RespectsConfirmEndGameAcrossAllInputPaths() {
        val engine = GameEngine(random = Random(1))
        val playable = emptyBoard()
        playable[9][0] = BubbleColor.BLUE
        playable[9][1] = BubbleColor.BLUE
        engine.loadBoard(playable, initialScore = 0)
        val controller = InputController(engine, settings = GameSettings(confirmEndGame = true))

        // Even with score == 0, valid moves remain -> all Dot 7 entry points ask for confirmation
        val expectedConfirm = listOf(FeedbackEvent.RequestNewGameConfirmation)
        assertEquals(expectedConfirm, controller.onSingleDot(7))
        assertEquals(expectedConfirm, controller.onDotChord(0x40))
        assertEquals(expectedConfirm, controller.onLetterCommand('7'))
        assertEquals(expectedConfirm, controller.onImeInput("\u2840"))
        assertFalse(engine.canUndo)
        assertEquals(BubbleColor.BLUE, engine.getCell(9, 0))

        // When no valid moves remain, confirmEndGame does not block resetting
        val finished = emptyBoard()
        finished[9][0] = BubbleColor.RED
        engine.loadBoard(finished, initialScore = 40)
        val resetWhenOver = controller.onSingleDot(7)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.GAME_OVER),
                FeedbackEvent.Speak("New board")
            ),
            resetWhenOver
        )
        assertEquals(0, engine.score)
        assertTrue(engine.canUndo)

        // When confirmEndGame is false, Dot 7 immediately resets even with valid moves
        engine.loadBoard(playable, initialScore = 10)
        controller.settings = controller.settings.copy(confirmEndGame = false)
        val immediateReset = controller.onSingleDot(7)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.GAME_OVER),
                FeedbackEvent.Speak("New board")
            ),
            immediateReset
        )
        assertEquals(0, engine.score)
        assertTrue(engine.canUndo)
    }

    @Test
    fun singleTapPopImmediatelyPopsMatchingClusterAndRejectsSingleton() {
        val engine = GameEngine(random = Random(1))
        val board = emptyBoard()
        board[9][0] = BubbleColor.BLUE
        board[9][1] = BubbleColor.BLUE
        board[9][2] = BubbleColor.GREEN
        board[9][3] = BubbleColor.GREEN
        board[9][4] = BubbleColor.RED
        engine.loadBoard(board)
        val controller = InputController(engine, settings = GameSettings(singleTapPop = true))

        // Enable Blue filter to confirm filter persists across single-tap pops
        controller.onSingleDot(1)
        assertEquals(BubbleColor.BLUE, controller.activeFilter)

        // Single board tap emits PDA SELECT tap sound and pops Blue pair immediately
        val pop1 = controller.onBoardCellTap(9, 0)
        assertEquals(FeedbackEvent.PlaySound(SoundEffect.SELECT), pop1.first())
        assertTrue(pop1.contains(FeedbackEvent.PlaySound(SoundEffect.POP)))
        assertEquals(2, engine.score)
        assertEquals(BubbleColor.BLUE, controller.lastPoppedColor)
        assertEquals(setOf(CellPos(9, 0), CellPos(9, 1)), controller.lastPoppedCells)
        assertTrue(engine.selectedCluster.isEmpty())
        assertEquals(BubbleColor.BLUE, controller.activeFilter)

        // After Blue pair empties cols 0..1, Standard mode packs remaining columns right:
        // Green pair moves to cols 8..9 (displayCols 16, 18) and Red singleton moves to col 10 (displayCol 20).
        val singleton = controller.onTouchCell(displayRow = 9, displayCol = 20)
        assertEquals(FeedbackEvent.PlaySound(SoundEffect.SELECT), singleton.first())
        assertTrue(singleton.contains(FeedbackEvent.PlaySound(SoundEffect.INVALID)))
        assertEquals(2, engine.score)

        // Empty cell emits SELECT tap sound and INVALID via onBoardCellTap
        val emptyTap = controller.onBoardCellTap(0, 0)
        assertEquals(FeedbackEvent.PlaySound(SoundEffect.SELECT), emptyTap.first())
        assertTrue(emptyTap.contains(FeedbackEvent.PlaySound(SoundEffect.INVALID)))

        // Valid cluster (Green pair at row 9, cols 8..9 -> displayCol 16) pops immediately via onTouchCell
        val pop2 = controller.onTouchCell(displayRow = 9, displayCol = 16)
        assertEquals(FeedbackEvent.PlaySound(SoundEffect.SELECT), pop2.first())
        assertTrue(pop2.contains(FeedbackEvent.PlaySound(SoundEffect.POP)))
        assertEquals(4, engine.score)
        assertEquals(BubbleColor.GREEN, controller.lastPoppedColor)
    }

    @Test
    fun completedBoardAnnouncesGameOverInsteadOfNoMatch() {
        val engine = GameEngine(random = Random(1))
        val finished = emptyBoard()
        finished[9][0] = BubbleColor.RED
        finished[9][1] = BubbleColor.BLUE
        engine.loadBoard(finished, initialScore = 100)
        val controller = InputController(engine)

        // Two-step tap mode
        val tap1 = controller.onBoardCellTap(9, 0)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.INVALID),
                FeedbackEvent.Speak("Game over")
            ),
            tap1
        )

        // Touch cell wrapper
        val touchCell = controller.onTouchCell(displayRow = 9, displayCol = 2)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.INVALID),
                FeedbackEvent.Speak("Game over")
            ),
            touchCell
        )

        // Keyboard Space on completed board
        engine.moveCursor(9, 0)
        val space = controller.onSpace()
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.INVALID),
                FeedbackEvent.Speak("Game over")
            ),
            space
        )

        // Single-tap pop mode emits SELECT tap sound followed by INVALID + "Game over"
        controller.settings = controller.settings.copy(singleTapPop = true)
        val singleTap = controller.onBoardCellTap(9, 0)
        assertEquals(
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.SELECT),
                FeedbackEvent.PlaySound(SoundEffect.INVALID),
                FeedbackEvent.Speak("Game over")
            ),
            singleTap
        )

        // When valid moves still exist, singleton continues to announce "No match"
        val playable = emptyBoard()
        playable[9][0] = BubbleColor.RED
        playable[9][1] = BubbleColor.BLUE
        playable[9][2] = BubbleColor.BLUE
        engine.loadBoard(playable)
        controller.settings = controller.settings.copy(singleTapPop = false)
        val singleton = controller.onBoardCellTap(9, 0)
        assertTrue(singleton.any { it is FeedbackEvent.Speak && it.text.startsWith("No match") })
    }
}
