package com.bubblebreaker.monarch.core

enum class BubbleColor(
    val code: Char,
    val displayName: String,
    val brailleChar: Char,
    val filterDot: Int,
    val chordMask: Int
) {
    BLUE('B', "Blue", '\u2803', 1, 0x03),      // ⠃ (dots 1-2)
    GREEN('G', "Green", '\u281B', 2, 0x1B),    // ⠛ (dots 1-2-4-5)
    PURPLE('P', "Purple", '\u280F', 3, 0x0F),  // ⠏ (dots 1-2-3-4)
    RED('R', "Red", '\u2817', 4, 0x17),        // ⠗ (dots 1-2-3-5)
    YELLOW('Y', "Yellow", '\u283D', 5, 0x3D);  // ⠽ (dots 1-3-4-5-6)

    companion object {
        fun fromDot(dot: Int): BubbleColor? = entries.firstOrNull { it.filterDot == dot }

        fun fromChordMask(mask: Int): BubbleColor? = entries.firstOrNull { it.chordMask == mask }

        fun fromLetter(ch: Char): BubbleColor? {
            val upper = ch.uppercaseChar()
            return entries.firstOrNull { it.code == upper }
        }
    }
}

enum class GameMode(val displayName: String, val hudLabel: String) {
    STANDARD("Standard", "Std"),
    CONTINUOUS("Continuous", "Cont"),
    SHIFTER("Shifter", "Shft"),
    MEGASHIFT("MegaShift", "Mega");

    fun next(): GameMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class GridPreset(val rows: Int, val cols: Int, val displayName: String) {
    MONARCH_NATIVE(10, 11, "Monarch 10 by 11"),
    CLASSIC_POCKET_PC(12, 11, "Classic 12 by 11");

    fun next(): GridPreset {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

data class CellPos(val row: Int, val col: Int)

data class BoardSnapshot(
    val grid: List<List<BubbleColor?>>,
    val score: Int,
    val cursor: CellPos,
    val viewportTop: Int,
    val mode: GameMode,
    val preset: GridPreset
)

sealed class SelectionResult {
    data class Highlighted(
        val color: BubbleColor,
        val cluster: Set<CellPos>,
        val points: Int
    ) : SelectionResult()

    data object NoMatch : SelectionResult()
}

data class PopResult(
    val popped: Boolean,
    val color: BubbleColor? = null,
    val groupSize: Int = 0,
    val pointsAwarded: Int = 0,
    val newScore: Int = 0,
    val columnsShifted: Boolean = false,
    val boardCleared: Boolean = false,
    val gameOver: Boolean = false
)

enum class SoundEffect {
    SELECT,
    NAV,
    POP,
    BIG_POP,
    SHIFT,
    INVALID,
    UNDO,
    GAME_OVER,
    BOARD_CLEAR,
    MENU_POP,
    MENU_SEL,
    MSG_BOX
}

sealed class FeedbackEvent {
    data class PlaySound(val effect: SoundEffect) : FeedbackEvent()
    data class Speak(val text: String) : FeedbackEvent()
    data object RequestNewGameConfirmation : FeedbackEvent()
}
