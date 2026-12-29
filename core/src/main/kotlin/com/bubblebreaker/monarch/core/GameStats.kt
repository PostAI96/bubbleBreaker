package com.bubblebreaker.monarch.core

data class ModeStats(
    val gamesPlayed: Int = 0,
    val totalScore: Long = 0L,
    val highScore: Int = 0
) {
    val averageScore: Int
        get() = if (gamesPlayed > 0) (totalScore / gamesPlayed).toInt() else 0
}

class StatsTracker(initial: Map<GameMode, ModeStats> = emptyMap()) {

    private val map: MutableMap<GameMode, ModeStats> = GameMode.entries
        .associateWith { initial[it] ?: ModeStats() }
        .toMutableMap()

    fun get(mode: GameMode): ModeStats = map[mode] ?: ModeStats()

    /**
     * Records a completed game score unless [guestMode] is enabled.
     * Returns true if a new high score was achieved for [mode].
     */
    fun recordGame(mode: GameMode, score: Int, guestMode: Boolean): Boolean {
        if (guestMode) return false
        val current = get(mode)
        val isNewHigh = score > current.highScore
        map[mode] = ModeStats(
            gamesPlayed = current.gamesPlayed + 1,
            totalScore = current.totalScore + score.toLong(),
            highScore = maxOf(current.highScore, score)
        )
        return isNewHigh
    }

    fun reset() {
        for (mode in GameMode.entries) {
            map[mode] = ModeStats()
        }
    }

    fun snapshot(): Map<GameMode, ModeStats> = map.toMap()
}
