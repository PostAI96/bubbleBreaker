package com.bubblebreaker.monarch.android

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import com.bubblebreaker.monarch.core.FeedbackEvent
import com.bubblebreaker.monarch.core.SoundEffect
import com.bubblebreaker.monarch.core.SoundTheme
import java.util.Locale

class AudioFeedbackManager(
    context: Context,
    private val speechOverride: ((String) -> Boolean)? = null,
    enableFallbackTts: Boolean = true
) : TextToSpeech.OnInitListener {

    private val handler = Handler(Looper.getMainLooper())
    private val soundPlayer = SoundEffectsPlayer.getInstance(context)

    var soundEffectsEnabled: Boolean = true
    var soundTheme: SoundTheme = SoundTheme.POCKET_PC_2003

    private var tts: TextToSpeech? = if (enableFallbackTts) {
        TextToSpeech(context.applicationContext, this)
    } else {
        null
    }
    private var ttsReady = false
    private var pendingSpeech: String? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val availability = tts?.isLanguageAvailable(Locale.US) ?: TextToSpeech.LANG_MISSING_DATA
            if (availability >= TextToSpeech.LANG_AVAILABLE) {
                tts?.language = Locale.US
            }
            ttsReady = true
            pendingSpeech?.let {
                speak(it)
                pendingSpeech = null
            }
        }
    }

    fun dispatch(events: List<FeedbackEvent>) {
        var sawPop = false
        for (event in events) {
            when (event) {
                is FeedbackEvent.PlaySound -> {
                    val delayMs = if (sawPop && event.effect == SoundEffect.SHIFT) {
                        SHIFT_DELAY_MS
                    } else {
                        0L
                    }
                    if (event.effect == SoundEffect.POP || event.effect == SoundEffect.BIG_POP) {
                        sawPop = true
                    }
                    if (delayMs > 0L) {
                        handler.postDelayed({ playSound(event.effect) }, delayMs)
                    } else {
                        playSound(event.effect)
                    }
                }
                is FeedbackEvent.Speak -> speak(event.text)
                is FeedbackEvent.RequestNewGameConfirmation -> Unit
            }
        }
    }

    fun playSound(effect: SoundEffect) {
        soundPlayer.play(effect, soundTheme, soundEffectsEnabled)
    }

    fun speak(text: String) {
        if (speechOverride?.invoke(text) == true) {
            return
        }
        val engine = tts ?: return
        if (!ttsReady) {
            pendingSpeech = text
            return
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "bb_${System.nanoTime()}")
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        tts?.stop()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }

    companion object {
        private const val SHIFT_DELAY_MS = 75L
    }
}
