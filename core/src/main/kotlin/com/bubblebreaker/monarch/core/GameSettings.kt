package com.bubblebreaker.monarch.core

enum class CoordinateFormat(val displayName: String) {
    OFF("Off"),
    ROW_COL("Row and Column"),
    COMPACT_NUMBERS("Compact Numbers"),
    LETTER_ROW_TOP_DOWN("Column Letter and Row (Top-Down)"),
    LETTER_ROW_BOTTOM_UP("Column Letter and Row (Bottom-Up)");

    fun next(): CoordinateFormat {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class SpeechOrder(val displayName: String) {
    COLOR_FIRST("Color First"),
    COORDINATES_FIRST("Coordinates First");

    fun next(): SpeechOrder {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class BreakerSet(val displayName: String) {
    COLORFUL("Colorful Breakers"),
    GRAYSCALE("Grayscale Breakers");

    fun next(): BreakerSet {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class SoundTheme(val displayName: String, val folderName: String) {
    POCKET_PC_2003("PocketPC 2003", "ppc2003"),
    WINDOWS_MOBILE_5("Windows Mobile 5", "wm5"),
    WINDOWS_MOBILE_6("Windows Mobile 6", "wm6");

    fun next(): SoundTheme {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

enum class DisplayMode(val displayName: String) {
    MONARCH_BRAILLE("Monarch Braille"),
    STANDARD_MOBILE("Standard Mobile");

    fun next(): DisplayMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

data class GameSettings(
    // Windows Mobile Bubble Breaker options
    val gameMode: GameMode = GameMode.STANDARD,
    val playSounds: Boolean = true,
    val soundTheme: SoundTheme = SoundTheme.POCKET_PC_2003,
    val confirmEndGame: Boolean = false,
    val displayBursts: Boolean = true,
    val guestMode: Boolean = false,
    val breakerSet: BreakerSet = BreakerSet.COLORFUL,
    val displayMode: DisplayMode = DisplayMode.MONARCH_BRAILLE,
    // Accessibility & Monarch options
    val gridPreset: GridPreset = GridPreset.MONARCH_NATIVE,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.ROW_COL,
    val speechOrder: SpeechOrder = SpeechOrder.COLOR_FIRST,
    val speakCoordsOnSelect: Boolean = true,
    val showCursorPin: Boolean = true,
    val singleTapPop: Boolean = false
)

object CoordinateFormatter {

    fun formatCoordinate(
        row: Int,
        col: Int,
        totalRows: Int,
        format: CoordinateFormat
    ): String? {
        return when (format) {
            CoordinateFormat.OFF -> null
            CoordinateFormat.ROW_COL -> "row ${row + 1}, column ${col + 1}"
            CoordinateFormat.COMPACT_NUMBERS -> "${row + 1}, ${col + 1}"
            CoordinateFormat.LETTER_ROW_TOP_DOWN -> {
                val letter = ('A' + col)
                "$letter${row + 1}"
            }
            CoordinateFormat.LETTER_ROW_BOTTOM_UP -> {
                val letter = ('A' + col)
                val bottomUpRow = totalRows - row
                "$letter$bottomUpRow"
            }
        }
    }

    fun formatCellSpeech(
        colorLabel: String,
        row: Int,
        col: Int,
        totalRows: Int,
        settings: GameSettings
    ): String {
        val coord = formatCoordinate(row, col, totalRows, settings.coordinateFormat)
            ?: return colorLabel
        return when (settings.speechOrder) {
            SpeechOrder.COLOR_FIRST -> "$colorLabel, $coord"
            SpeechOrder.COORDINATES_FIRST -> "$coord, $colorLabel"
        }
    }

    fun formatSelectionSpeech(
        colorName: String,
        groupSize: Int,
        points: Int,
        row: Int,
        col: Int,
        totalRows: Int,
        settings: GameSettings
    ): String {
        val base = "$colorName, group of $groupSize, $points points"
        if (!settings.speakCoordsOnSelect) return base
        val coord = formatCoordinate(row, col, totalRows, settings.coordinateFormat)
            ?: return base
        return when (settings.speechOrder) {
            SpeechOrder.COLOR_FIRST -> "$base, $coord"
            SpeechOrder.COORDINATES_FIRST -> "$coord, $base"
        }
    }
}
