package com.bubblebreaker.monarch.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameSettingsAndStatsTest {

    @Test
    fun coordinateFormatterSupportsAllFiveFormats() {
        assertNull(CoordinateFormatter.formatCoordinate(2, 4, 10, CoordinateFormat.OFF))
        assertEquals("row 3, column 5", CoordinateFormatter.formatCoordinate(2, 4, 10, CoordinateFormat.ROW_COL))
        assertEquals("3, 5", CoordinateFormatter.formatCoordinate(2, 4, 10, CoordinateFormat.COMPACT_NUMBERS))
        assertEquals("E3", CoordinateFormatter.formatCoordinate(2, 4, 10, CoordinateFormat.LETTER_ROW_TOP_DOWN))
        assertEquals("E8", CoordinateFormatter.formatCoordinate(2, 4, 10, CoordinateFormat.LETTER_ROW_BOTTOM_UP))
        // Bottom-left on 10x11 grid
        assertEquals("A1", CoordinateFormatter.formatCoordinate(9, 0, 10, CoordinateFormat.LETTER_ROW_BOTTOM_UP))
        // Bottom-right on 12x11 grid
        assertEquals("K12", CoordinateFormatter.formatCoordinate(11, 10, 12, CoordinateFormat.LETTER_ROW_TOP_DOWN))
        assertEquals("K1", CoordinateFormatter.formatCoordinate(11, 10, 12, CoordinateFormat.LETTER_ROW_BOTTOM_UP))
    }

    @Test
    fun speechOrderControlsCellAndSelectionAnnouncements() {
        val colorFirst = GameSettings(
            coordinateFormat = CoordinateFormat.LETTER_ROW_TOP_DOWN,
            speechOrder = SpeechOrder.COLOR_FIRST,
            speakCoordsOnSelect = true
        )
        assertEquals("Blue, E3", CoordinateFormatter.formatCellSpeech("Blue", 2, 4, 10, colorFirst))
        assertEquals(
            "Blue, group of 7, 42 points, E3",
            CoordinateFormatter.formatSelectionSpeech("Blue", 7, 42, 2, 4, 10, colorFirst)
        )

        val coordsFirst = colorFirst.copy(speechOrder = SpeechOrder.COORDINATES_FIRST)
        assertEquals("E3, Blue", CoordinateFormatter.formatCellSpeech("Blue", 2, 4, 10, coordsFirst))
        assertEquals(
            "E3, Blue, group of 7, 42 points",
            CoordinateFormatter.formatSelectionSpeech("Blue", 7, 42, 2, 4, 10, coordsFirst)
        )

        val noCoordsOnSelect = colorFirst.copy(speakCoordsOnSelect = false)
        assertEquals(
            "Blue, group of 7, 42 points",
            CoordinateFormatter.formatSelectionSpeech("Blue", 7, 42, 2, 4, 10, noCoordsOnSelect)
        )
    }

    @Test
    fun statsTrackerComputesAveragesHighScoresRespectsGuestModeAndResets() {
        val stats = StatsTracker()
        assertEquals(0, stats.get(GameMode.STANDARD).gamesPlayed)
        assertEquals(0, stats.get(GameMode.STANDARD).averageScore)
        assertEquals(0, stats.get(GameMode.STANDARD).highScore)

        assertTrue(stats.recordGame(GameMode.STANDARD, 120, guestMode = false))
        assertFalse(stats.recordGame(GameMode.STANDARD, 80, guestMode = false))
        assertTrue(stats.recordGame(GameMode.STANDARD, 250, guestMode = false))

        val std = stats.get(GameMode.STANDARD)
        assertEquals(3, std.gamesPlayed)
        assertEquals(150, std.averageScore)
        assertEquals(250, std.highScore)

        // Guest mode must not affect recorded stats
        assertFalse(stats.recordGame(GameMode.STANDARD, 999, guestMode = true))
        assertEquals(3, stats.get(GameMode.STANDARD).gamesPlayed)
        assertEquals(250, stats.get(GameMode.STANDARD).highScore)

        stats.reset()
        assertEquals(0, stats.get(GameMode.STANDARD).gamesPlayed)
        assertEquals(0, stats.get(GameMode.STANDARD).highScore)
    }

    @Test
    fun soundThemeDefaultsFoldersDisplayNamesAndCycles() {
        assertEquals(SoundTheme.POCKET_PC_2003, GameSettings().soundTheme)
        assertEquals("ppc2003", SoundTheme.POCKET_PC_2003.folderName)
        assertEquals("wm5", SoundTheme.WINDOWS_MOBILE_5.folderName)
        assertEquals("wm6", SoundTheme.WINDOWS_MOBILE_6.folderName)
        assertEquals("PocketPC 2003", SoundTheme.POCKET_PC_2003.displayName)
        assertEquals("Windows Mobile 5", SoundTheme.WINDOWS_MOBILE_5.displayName)
        assertEquals("Windows Mobile 6", SoundTheme.WINDOWS_MOBILE_6.displayName)
        assertEquals(SoundTheme.WINDOWS_MOBILE_5, SoundTheme.POCKET_PC_2003.next())
        assertEquals(SoundTheme.WINDOWS_MOBILE_6, SoundTheme.WINDOWS_MOBILE_5.next())
        assertEquals(SoundTheme.POCKET_PC_2003, SoundTheme.WINDOWS_MOBILE_6.next())
    }

    @Test
    fun displayModeDefaultsAndCycles() {
        assertEquals(DisplayMode.MONARCH_BRAILLE, GameSettings().displayMode)
        assertEquals(DisplayMode.STANDARD_MOBILE, DisplayMode.MONARCH_BRAILLE.next())
        assertEquals(DisplayMode.MONARCH_BRAILLE, DisplayMode.STANDARD_MOBILE.next())
    }
}
