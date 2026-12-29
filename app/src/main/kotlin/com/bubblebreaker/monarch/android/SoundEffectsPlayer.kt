package com.bubblebreaker.monarch.android

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import com.bubblebreaker.monarch.R
import com.bubblebreaker.monarch.core.SoundEffect
import com.bubblebreaker.monarch.core.SoundTheme
import java.util.Collections

class SoundEffectsPlayer private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val soundPool: SoundPool
    private val baseSoundIds: Map<SoundEffect, Int>
    private val themedSoundIds: Map<Pair<SoundTheme, SoundEffect>, Int>
    private val loadedIds: MutableSet<Int> = Collections.synchronizedSet(HashSet())

    init {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attributes)
            .build()

        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedIds.add(sampleId)
            } else {
                Log.e(TAG, "Failed loading soundId=$sampleId status=$status")
            }
        }

        val baseMap = mapOf(
            SoundEffect.SELECT to soundPool.load(appContext, R.raw.select, 1),
            SoundEffect.NAV to soundPool.load(appContext, R.raw.nav, 1),
            SoundEffect.POP to soundPool.load(appContext, R.raw.pop, 1),
            SoundEffect.BIG_POP to soundPool.load(appContext, R.raw.woopop, 1),
            SoundEffect.UNDO to soundPool.load(appContext, R.raw.undo, 1),
            SoundEffect.GAME_OVER to soundPool.load(appContext, R.raw.gameover, 1),
            SoundEffect.BOARD_CLEAR to soundPool.load(appContext, R.raw.clear, 1)
        )
        baseSoundIds = baseMap

        val themedMap = HashMap<Pair<SoundTheme, SoundEffect>, Int>()
        val assets = appContext.assets
        for (theme in SoundTheme.entries) {
            val dir = "sounds/${theme.folderName}"
            val available = try {
                assets.list(dir)?.associateBy { it.lowercase() } ?: emptyMap()
            } catch (e: Exception) {
                Log.e(TAG, "Failed listing assets in $dir", e)
                emptyMap()
            }

            fun loadThemed(effect: SoundEffect, vararg candidates: String) {
                val fileName = candidates.firstNotNullOfOrNull { available[it.lowercase()] }
                if (fileName == null) {
                    Log.e(TAG, "Missing asset for $theme $effect (tried ${candidates.joinToString()}) in $dir")
                    return
                }
                val assetPath = "$dir/$fileName"
                try {
                    assets.openFd(assetPath).use { afd ->
                        val sampleId = soundPool.load(afd, 1)
                        themedMap[theme to effect] = sampleId
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed opening asset $assetPath for $theme $effect", e)
                }
            }

            loadThemed(SoundEffect.INVALID, "default.wav")
            loadThemed(SoundEffect.SHIFT, "notify.wav")
            loadThemed(SoundEffect.MENU_POP, "menupop.wav")
            loadThemed(SoundEffect.MENU_SEL, "menusel.wav", "hwandsw.wav")
            loadThemed(SoundEffect.MSG_BOX, "msgbox.wav")
        }
        themedSoundIds = themedMap
    }

    fun play(effect: SoundEffect, theme: SoundTheme, enabled: Boolean) {
        if (!enabled) return
        val id = themedSoundIds[theme to effect] ?: baseSoundIds[effect] ?: return
        if (id in loadedIds) {
            soundPool.play(id, 1.0f, 1.0f, 1, 0, 1.0f)
        }
    }

    companion object {
        private const val TAG = "SoundEffectsPlayer"

        @Volatile
        private var instance: SoundEffectsPlayer? = null

        fun getInstance(context: Context): SoundEffectsPlayer {
            return instance ?: synchronized(this) {
                instance ?: SoundEffectsPlayer(context).also { instance = it }
            }
        }
    }
}
