package com.bubblebreaker.monarch.core

import java.util.ArrayDeque
import kotlin.random.Random

class GameEngine(
    initialMode: GameMode = GameMode.STANDARD,
    initialPreset: GridPreset = GridPreset.MONARCH_NATIVE,
    private val random: Random = Random.Default
) {
    var mode: GameMode = initialMode
        private set

    var preset: GridPreset = initialPreset
        private set

    val rows: Int
        get() = preset.rows

    val cols: Int
        get() = preset.cols

    var score: Int = 0
        private set

    var cursor: CellPos = CellPos(0, 0)
        private set

    var viewportTop: Int = 0
        private set

    var selectedCluster: Set<CellPos> = emptySet()
        private set

    var selectedColor: BubbleColor? = null
        private set

    var selectedPoints: Int = 0
        private set

    private var grid: Array<Array<BubbleColor?>> = Array(initialPreset.rows) {
        arrayOfNulls(initialPreset.cols)
    }

    private val undoStack: ArrayDeque<BoardSnapshot> = ArrayDeque()

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val undoDepth: Int
        get() = undoStack.size

    init {
        newBoard(saveUndo = false)
    }

    fun getCell(row: Int, col: Int): BubbleColor? {
        if (row !in 0 until rows || col !in 0 until cols) return null
        return grid[row][col]
    }

    fun newBoard(saveUndo: Boolean = false) {
        if (saveUndo) {
            pushSnapshot()
        } else {
            undoStack.clear()
        }
        grid = generatePlayableGrid()
        score = 0
        clearSelection()
        viewportTop = 0
        cursor = CellPos(0, 0)
    }

    fun loadBoard(
        cells: List<List<BubbleColor?>>,
        initialScore: Int = 0,
        clearUndo: Boolean = true
    ) {
        require(cells.size == rows) { "Expected $rows rows, got ${cells.size}" }
        require(cells.all { it.size == cols }) { "Expected $cols cols in every row" }
        grid = Array(rows) { r ->
            Array(cols) { c -> cells[r][c] }
        }
        score = initialScore
        clearSelection()
        if (clearUndo) {
            undoStack.clear()
        }
        viewportTop = 0
        cursor = CellPos(
            row = cursor.row.coerceIn(0, rows - 1),
            col = cursor.col.coerceIn(0, cols - 1)
        )
        updateViewportForCursor()
    }

    fun setMode(newMode: GameMode, saveUndo: Boolean = true) {
        if (saveUndo) {
            pushSnapshot()
        }
        mode = newMode
        grid = generatePlayableGrid()
        score = 0
        clearSelection()
        viewportTop = 0
        cursor = CellPos(0, 0)
    }

    fun setGridPreset(newPreset: GridPreset, saveUndo: Boolean = true) {
        if (saveUndo) {
            pushSnapshot()
        }
        preset = newPreset
        grid = generatePlayableGrid()
        score = 0
        clearSelection()
        viewportTop = 0
        cursor = CellPos(0, 0)
    }

    fun findCluster(row: Int, col: Int): Set<CellPos> {
        val target = getCell(row, col) ?: return emptySet()
        val visited = LinkedHashSet<CellPos>()
        val queue = ArrayDeque<CellPos>()
        val start = CellPos(row, col)
        visited.add(start)
        queue.add(start)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            for (dir in ORTHOGONAL_DIRS) {
                val nr = current.row + dir.first
                val nc = current.col + dir.second
                if (nr in 0 until rows && nc in 0 until cols) {
                    val next = CellPos(nr, nc)
                    if (next !in visited && grid[nr][nc] == target) {
                        visited.add(next)
                        queue.add(next)
                    }
                }
            }
        }
        return visited
    }

    fun calculatePoints(groupSize: Int): Int =
        if (groupSize >= 2) groupSize * (groupSize - 1) else 0

    fun selectAt(row: Int, col: Int): SelectionResult {
        if (row !in 0 until rows || col !in 0 until cols) {
            clearSelection()
            return SelectionResult.NoMatch
        }
        cursor = CellPos(row, col)
        updateViewportForCursor()

        val color = grid[row][col] ?: run {
            clearSelection()
            return SelectionResult.NoMatch
        }
        val cluster = findCluster(row, col)
        if (cluster.size < 2) {
            clearSelection()
            return SelectionResult.NoMatch
        }
        val points = calculatePoints(cluster.size)
        selectedCluster = cluster
        selectedColor = color
        selectedPoints = points
        return SelectionResult.Highlighted(color, cluster, points)
    }

    fun clearSelection() {
        selectedCluster = emptySet()
        selectedColor = null
        selectedPoints = 0
    }

    fun popSelected(): PopResult {
        val cluster = selectedCluster
        val color = selectedColor
        if (cluster.size < 2 || color == null) {
            return PopResult(popped = false)
        }

        pushSnapshot()

        val groupSize = cluster.size
        val points = calculatePoints(groupSize)
        score += points

        for (pos in cluster) {
            grid[pos.row][pos.col] = null
        }
        clearSelection()

        applyVerticalGravity()
        val columnsShifted = applyHorizontalShift()
        if (mode == GameMode.CONTINUOUS || mode == GameMode.MEGASHIFT) {
            replenishEmptyLeftColumns()
        }

        val boardCleared = isBoardClear()
        val gameOver = !hasValidMoves()

        return PopResult(
            popped = true,
            color = color,
            groupSize = groupSize,
            pointsAwarded = points,
            newScore = score,
            columnsShifted = columnsShifted,
            boardCleared = boardCleared,
            gameOver = gameOver
        )
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        val snapshot = undoStack.removeLast()
        preset = snapshot.preset
        mode = snapshot.mode
        score = snapshot.score
        cursor = snapshot.cursor
        viewportTop = snapshot.viewportTop
        grid = Array(snapshot.preset.rows) { r ->
            Array(snapshot.preset.cols) { c -> snapshot.grid[r][c] }
        }
        clearSelection()
        return true
    }

    fun moveCursor(dRow: Int, dCol: Int): CellPos {
        val newRow = (cursor.row + dRow).coerceIn(0, rows - 1)
        val newCol = (cursor.col + dCol).coerceIn(0, cols - 1)
        cursor = CellPos(newRow, newCol)
        updateViewportForCursor()
        return cursor
    }

    private fun generatePlayableGrid(): Array<Array<BubbleColor?>> {
        val colors = BubbleColor.entries
        var candidate: Array<Array<BubbleColor?>>
        var attempts = 0
        do {
            candidate = Array(rows) {
                Array(cols) { colors[random.nextInt(colors.size)] }
            }
            attempts++
        } while (!hasValidMoves(candidate) && attempts < 20)
        return candidate
    }

    private fun hasValidMoves(targetGrid: Array<Array<BubbleColor?>>): Boolean {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val color = targetGrid[r][c] ?: continue
                if (c + 1 < cols && targetGrid[r][c + 1] == color) return true
                if (r + 1 < rows && targetGrid[r + 1][c] == color) return true
            }
        }
        return false
    }

    fun hasValidMoves(): Boolean = hasValidMoves(grid)

    fun isBoardClear(): Boolean {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (grid[r][c] != null) return false
            }
        }
        return true
    }

    private fun updateViewportForCursor() {
        val maxTop = (rows - VISIBLE_ROWS).coerceAtLeast(0)
        if (maxTop == 0) {
            viewportTop = 0
            return
        }
        if (cursor.row < viewportTop) {
            viewportTop = 0
        } else if (cursor.row >= viewportTop + VISIBLE_ROWS) {
            viewportTop = maxTop
        }
    }

    private fun pushSnapshot() {
        val gridCopy = List(rows) { r ->
            List(cols) { c -> grid[r][c] }
        }
        undoStack.addLast(
            BoardSnapshot(
                grid = gridCopy,
                score = score,
                cursor = cursor,
                viewportTop = viewportTop,
                mode = mode,
                preset = preset
            )
        )
    }

    private fun applyVerticalGravity() {
        for (c in 0 until cols) {
            var writeRow = rows - 1
            for (r in rows - 1 downTo 0) {
                val bubble = grid[r][c]
                if (bubble != null) {
                    if (writeRow != r) {
                        grid[writeRow][c] = bubble
                        grid[r][c] = null
                    }
                    writeRow--
                }
            }
        }
    }

    private fun applyHorizontalShift(): Boolean {
        return when (mode) {
            GameMode.STANDARD, GameMode.CONTINUOUS -> collapseEmptyColumnsRight()
            GameMode.SHIFTER, GameMode.MEGASHIFT -> shiftRowsRight()
        }
    }

    private fun collapseEmptyColumnsRight(): Boolean {
        var shifted = false
        var writeCol = cols - 1
        for (readCol in cols - 1 downTo 0) {
            val isNonEmpty = grid[rows - 1][readCol] != null
            if (isNonEmpty) {
                if (writeCol != readCol) {
                    shifted = true
                    for (r in 0 until rows) {
                        grid[r][writeCol] = grid[r][readCol]
                        grid[r][readCol] = null
                    }
                }
                writeCol--
            }
        }
        return shifted
    }

    private fun shiftRowsRight(): Boolean {
        var shifted = false
        for (r in 0 until rows) {
            var writeCol = cols - 1
            for (readCol in cols - 1 downTo 0) {
                val bubble = grid[r][readCol]
                if (bubble != null) {
                    if (writeCol != readCol) {
                        shifted = true
                        grid[r][writeCol] = bubble
                        grid[r][readCol] = null
                    }
                    writeCol--
                }
            }
        }
        return shifted
    }

    private fun replenishEmptyLeftColumns() {
        val colors = BubbleColor.entries
        for (c in 0 until cols) {
            if (grid[rows - 1][c] == null) {
                val height = if (rows >= 2) random.nextInt(2, rows + 1) else rows
                for (r in (rows - height) until rows) {
                    grid[r][c] = colors[random.nextInt(colors.size)]
                }
            }
        }
    }

    companion object {
        const val VISIBLE_ROWS = 10

        private val ORTHOGONAL_DIRS = arrayOf(
            -1 to 0,
            1 to 0,
            0 to -1,
            0 to 1
        )
    }
}
