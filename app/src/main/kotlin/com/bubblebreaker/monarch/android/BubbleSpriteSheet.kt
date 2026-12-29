package com.bubblebreaker.monarch.android

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.bubblebreaker.monarch.core.BubbleColor

class BubbleSpriteSheet(context: Context) {

    private val colorBubbles: Map<BubbleColor, Bitmap>
    private val colorBursts: Map<BubbleColor, Bitmap>
    private val grayBubbles: Map<BubbleColor, Bitmap>
    private val grayBursts: Map<BubbleColor, Bitmap>

    init {
        val assets = context.applicationContext.assets
        val opts = BitmapFactory.Options().apply { inScaled = false }

        fun loadMap(folder: String, prefix: String = ""): Map<BubbleColor, Bitmap> {
            val map = HashMap<BubbleColor, Bitmap>()
            for (color in BubbleColor.entries) {
                val path = "sprites/$folder/$prefix${color.displayName.lowercase()}.png"
                try {
                    assets.open(path).use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)?.let { bmp ->
                            map[color] = bmp
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed loading sprite $path", e)
                }
            }
            return map
        }

        colorBubbles = loadMap("color")
        colorBursts = loadMap("color", "burst_")
        grayBubbles = loadMap("grayscale")
        grayBursts = loadMap("grayscale", "burst_")
    }

    fun bubbleFor(color: BubbleColor, grayscale: Boolean): Bitmap? =
        if (grayscale) grayBubbles[color] else colorBubbles[color]

    fun burstFor(color: BubbleColor, grayscale: Boolean): Bitmap? =
        if (grayscale) grayBursts[color] else colorBursts[color]

    companion object {
        private const val TAG = "BubbleSpriteSheet"
    }
}
