package com.bubblebreaker.monarch.core

class InputController(
    val engine: GameEngine,
    private val renderer: BrailleRenderer = BrailleRenderer(),
    var settings: GameSettings = GameSettings(),
    var stats: StatsTracker = StatsTracker()
) {
    var activeFilter: BubbleColor? = null
        private set

    var lastPoppedCells: Set<CellPos> = emptySet()
        private set

    var lastPoppedColor: BubbleColor? = null
        private set

    private var lastSelectionWasTouch: Boolean = false

    fun currentFrame(): BrailleFrame = renderer.render(engine, activeFilter)

    fun onSingleDot(dot: Int): List<FeedbackEvent> {
        return when (dot) {
            in 1..5 -> toggleFilter(BubbleColor.fromDot(dot)!!)
            6 -> clearFilter()
            7 -> requestNewGame()
            8 -> onPopOrSelect()
            else -> emptyList()
        }
    }

    fun onDotChord(dotMask: Int): List<FeedbackEvent> {
        // Single-dot masks map straight to single-dot actions
        val singleDot = SINGLE_DOT_MASKS[dotMask]
        if (singleDot != null) {
            return onSingleDot(singleDot)
        }

        // Color chords: b, g, p, r, y
        val color = BubbleColor.fromChordMask(dotMask)
        if (color != null) {
            return toggleFilter(color)
        }

        return when (dotMask) {
            CHORD_E -> clearFilter()
            CHORD_U -> onUndo()
            CHORD_M -> onCycleMode()
            CHORD_V -> onToggleGridPreset()
            else -> emptyList()
        }
    }

    fun onLetterCommand(ch: Char): List<FeedbackEvent> {
        if (ch in '1'..'8') {
            return onSingleDot(ch - '0')
        }
        val lower = ch.lowercaseChar()
        val color = BubbleColor.fromLetter(lower)
        if (color != null) {
            return toggleFilter(color)
        }
        return when (lower) {
            'e' -> clearFilter()
            'u' -> onUndo()
            'm' -> onCycleMode()
            'v' -> onToggleGridPreset()
            else -> emptyList()
        }
    }

    fun onImeInput(rawText: String): List<FeedbackEvent> {
        if (rawText.isEmpty()) return emptyList()
        if (rawText == " ") return onSpace()
        if (rawText == "\n" || rawText == "\r" || rawText == "\r\n") return onPopOrSelect()
        if (rawText.length == 1 && rawText[0] in '\u2801'..'\u28FF') {
            return onDotChord(rawText[0].code - 0x2800)
        }
        val trimmed = rawText.trim().lowercase()
        if (trimmed.isEmpty()) return emptyList()
        return when (trimmed) {
            "b", "but" -> toggleFilter(BubbleColor.BLUE)
            "g", "go" -> toggleFilter(BubbleColor.GREEN)
            "p", "people" -> toggleFilter(BubbleColor.PURPLE)
            "r", "rather" -> toggleFilter(BubbleColor.RED)
            "y", "you" -> toggleFilter(BubbleColor.YELLOW)
            "e", "every" -> clearFilter()
            "u", "us" -> onUndo()
            "m", "more" -> onCycleMode()
            "v", "very" -> onToggleGridPreset()
            "a" -> onSingleDot(1)
            else -> if (trimmed.length == 1) onLetterCommand(trimmed[0]) else emptyList()
        }
    }

    fun onSpace(): List<FeedbackEvent> {
        lastSelectionWasTouch = false
        return selectAtCurrentOrPos(engine.cursor.row, engine.cursor.col, SoundEffect.NAV)
    }

    fun onPopOrSelect(): List<FeedbackEvent> {
        if (engine.selectedCluster.isNotEmpty() &&
            (engine.cursor in engine.selectedCluster || lastSelectionWasTouch)
        ) {
            return performPop()
        }
        lastSelectionWasTouch = false
        return selectAtCurrentOrPos(engine.cursor.row, engine.cursor.col, SoundEffect.NAV)
    }

    fun onDpad(dRow: Int, dCol: Int): List<FeedbackEvent> {
        val pos = engine.moveCursor(dRow, dCol)
        lastSelectionWasTouch = false
        val cell = engine.getCell(pos.row, pos.col)
        val label = when {
            cell == null -> "Empty"
            activeFilter != null && cell != activeFilter -> "Hidden"
            else -> cell.displayName
        }
        val speech = CoordinateFormatter.formatCellSpeech(
            colorLabel = label,
            row = pos.row,
            col = pos.col,
            totalRows = engine.rows,
            settings = settings
        )
        return listOf(
            FeedbackEvent.PlaySound(SoundEffect.NAV),
            FeedbackEvent.Speak(speech)
        )
    }

    fun onBackKey(): Pair<Boolean, List<FeedbackEvent>> {
        if (activeFilter != null) {
            return true to clearFilter()
        }
        if (engine.selectedCluster.isNotEmpty()) {
            engine.clearSelection()
            lastSelectionWasTouch = false
            return true to listOf(FeedbackEvent.Speak("Selection cleared"))
        }
        return false to emptyList()
    }

    fun onBoardCellTap(boardRow: Int, boardCol: Int): List<FeedbackEvent> {
        if (boardRow !in 0 until engine.rows || boardCol !in 0 until engine.cols) {
            return emptyList()
        }
        val pos = CellPos(boardRow, boardCol)
        if (pos in engine.selectedCluster) {
            return performPop()
        }
        if (settings.singleTapPop) {
            val tapSound = listOf(FeedbackEvent.PlaySound(SoundEffect.SELECT))
            return when (engine.selectAt(boardRow, boardCol)) {
                is SelectionResult.Highlighted -> tapSound + performPop()
                SelectionResult.NoMatch -> tapSound + noMatchEvents(boardRow, boardCol)
            }
        }
        lastSelectionWasTouch = true
        return selectAtCurrentOrPos(boardRow, boardCol, SoundEffect.SELECT)
    }

    fun onTouchCell(displayRow: Int, displayCol: Int): List<FeedbackEvent> {
        if (displayRow !in 0 until BrailleRenderer.LINES ||
            displayCol !in 0 until BrailleRenderer.WIDTH
        ) {
            return emptyList()
        }

        // Playable grid: columns 0..21
        if (displayCol < BrailleRenderer.GRID_COLS) {
            val boardRow = engine.viewportTop + displayRow
            val boardCol = displayCol / 2
            return onBoardCellTap(boardRow, boardCol)
        }

        // HUD: columns 23..31
        if (displayCol >= BrailleRenderer.HUD_START_COL) {
            return when (displayRow) {
                9 -> onUndo()
                in 7..8 -> onCycleMode()
                in 5..6 -> {
                    if (activeFilter != null) {
                        clearFilter()
                    } else {
                        listOf(FeedbackEvent.Speak("All colors"))
                    }
                }
                in 0..1 -> listOf(FeedbackEvent.Speak("Score ${engine.score}"))
                else -> emptyList()
            }
        }

        return emptyList()
    }

    fun toggleFilter(color: BubbleColor): List<FeedbackEvent> {
        if (activeFilter == color) {
            activeFilter = null
            return listOf(FeedbackEvent.Speak("All colors"))
        }
        activeFilter = color
        if (engine.selectedColor != null && engine.selectedColor != color) {
            engine.clearSelection()
            lastSelectionWasTouch = false
        }
        return listOf(FeedbackEvent.Speak("Filter ${color.displayName}"))
    }

    fun clearFilter(): List<FeedbackEvent> {
        activeFilter = null
        return listOf(FeedbackEvent.Speak("All colors"))
    }

    fun onUndo(): List<FeedbackEvent> {
        lastSelectionWasTouch = false
        return if (engine.undo()) {
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.UNDO),
                FeedbackEvent.Speak("Undone")
            )
        } else {
            listOf(
                FeedbackEvent.PlaySound(SoundEffect.INVALID),
                FeedbackEvent.Speak("Nothing to undo")
            )
        }
    }

    fun requestNewGame(): List<FeedbackEvent> {
        if (settings.confirmEndGame && engine.hasValidMoves()) {
            return listOf(FeedbackEvent.RequestNewGameConfirmation)
        }
        return resetBoard()
    }

    fun resetBoard(): List<FeedbackEvent> {
        engine.newBoard(saveUndo = true)
        activeFilter = null
        lastSelectionWasTouch = false
        return listOf(
            FeedbackEvent.PlaySound(SoundEffect.GAME_OVER),
            FeedbackEvent.Speak("New board")
        )
    }

    fun onCycleMode(): List<FeedbackEvent> {
        val next = engine.mode.next()
        engine.setMode(next, saveUndo = true)
        activeFilter = null
        lastSelectionWasTouch = false
        return listOf(FeedbackEvent.Speak("Mode ${next.displayName}"))
    }

    fun onToggleGridPreset(): List<FeedbackEvent> {
        val next = engine.preset.next()
        engine.setGridPreset(next, saveUndo = true)
        activeFilter = null
        lastSelectionWasTouch = false
        return listOf(FeedbackEvent.Speak("Grid ${next.displayName}"))
    }

    private fun selectAtCurrentOrPos(
        row: Int,
        col: Int,
        soundEffect: SoundEffect = SoundEffect.SELECT
    ): List<FeedbackEvent> {
        return when (val result = engine.selectAt(row, col)) {
            is SelectionResult.Highlighted -> {
                val speech = CoordinateFormatter.formatSelectionSpeech(
                    colorName = result.color.displayName,
                    groupSize = result.cluster.size,
                    points = result.points,
                    row = row,
                    col = col,
                    totalRows = engine.rows,
                    settings = settings
                )
                listOf(
                    FeedbackEvent.PlaySound(soundEffect),
                    FeedbackEvent.Speak(speech)
                )
            }
            SelectionResult.NoMatch -> noMatchEvents(row, col)
        }
    }

    private fun noMatchEvents(row: Int, col: Int): List<FeedbackEvent> {
        if (!engine.hasValidMoves()) {
            return listOf(
                FeedbackEvent.PlaySound(SoundEffect.INVALID),
                FeedbackEvent.Speak("Game over")
            )
        }
        val coord = if (settings.speakCoordsOnSelect) {
            CoordinateFormatter.formatCoordinate(row, col, engine.rows, settings.coordinateFormat)
        } else {
            null
        }
        val speech = if (coord != null) "No match, $coord" else "No match"
        return listOf(
            FeedbackEvent.PlaySound(SoundEffect.INVALID),
            FeedbackEvent.Speak(speech)
        )
    }

    private fun performPop(): List<FeedbackEvent> {
        val poppedSnapshot = engine.selectedCluster
        val poppedColor = engine.selectedColor
        val result = engine.popSelected()
        lastSelectionWasTouch = false
        if (!result.popped) {
            lastPoppedCells = emptySet()
            lastPoppedColor = null
            val message = if (!engine.hasValidMoves()) "Game over" else "No match"
            return listOf(
                FeedbackEvent.PlaySound(SoundEffect.INVALID),
                FeedbackEvent.Speak(message)
            )
        }
        lastPoppedCells = poppedSnapshot
        lastPoppedColor = poppedColor

        // Filter persistence: activeFilter is intentionally NOT cleared on pop.
        val popEffect = if (result.groupSize >= BIG_POP_THRESHOLD) {
            SoundEffect.BIG_POP
        } else {
            SoundEffect.POP
        }
        val events = mutableListOf<FeedbackEvent>(FeedbackEvent.PlaySound(popEffect))
        if (result.columnsShifted) {
            events.add(FeedbackEvent.PlaySound(SoundEffect.SHIFT))
        }
        when {
            result.boardCleared -> {
                val isNewHigh = stats.recordGame(engine.mode, result.newScore, settings.guestMode)
                val prefix = if (isNewHigh) "New High Score! " else ""
                events.add(FeedbackEvent.PlaySound(SoundEffect.BOARD_CLEAR))
                events.add(FeedbackEvent.Speak("${prefix}Board clear! Score ${result.newScore}"))
            }
            result.gameOver -> {
                val isNewHigh = stats.recordGame(engine.mode, result.newScore, settings.guestMode)
                val prefix = if (isNewHigh) "New High Score! " else ""
                val endSound = if (isNewHigh) SoundEffect.BOARD_CLEAR else SoundEffect.GAME_OVER
                events.add(FeedbackEvent.PlaySound(endSound))
                events.add(FeedbackEvent.Speak("${prefix}Game over. Final score ${result.newScore}"))
            }
            else -> {
                events.add(FeedbackEvent.Speak("${result.pointsAwarded} points, score ${result.newScore}"))
            }
        }
        return events
    }

    companion object {
        private val SINGLE_DOT_MASKS: Map<Int, Int> = mapOf(
            0x01 to 1,
            0x02 to 2,
            0x04 to 3,
            0x08 to 4,
            0x10 to 5,
            0x20 to 6,
            0x40 to 7,
            0x80 to 8
        )

        const val BIG_POP_THRESHOLD = 10
        const val CHORD_E = 0x11  // dots 1-5
        const val CHORD_U = 0x25  // dots 1-3-6
        const val CHORD_M = 0x0D  // dots 1-3-4
        const val CHORD_V = 0x27  // dots 1-2-3-6
    }
}
