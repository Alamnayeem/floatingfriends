package com.floatingfriends.animation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.floatingfriends.characters.CharacterType
import java.io.IOException
import java.util.Properties
import kotlin.math.abs
import kotlin.math.cos

/** A looping set of transparent frames. */
class SpriteAnimation(val frames: List<Bitmap>, val fps: Float, val restFrame: Int)

/**
 * Loads character artwork from assets/characters/<folder>/.
 *
 * Supported layouts (first one that works is used):
 *  1. sheet.png  - horizontal sprite sheet with `frames` equally wide frames (see meta.properties)
 *  2. frame_0.png, frame_1.png, ...  - one transparent PNG per frame
 * If nothing can be loaded, simple generated artwork is used so the app never crashes.
 */
class SpriteLoader(private val context: Context) {

    private val cache = HashMap<CharacterType, SpriteAnimation>()

    fun get(type: CharacterType): SpriteAnimation =
        cache.getOrPut(type) { load(type) ?: FallbackSprites.create(type) }

    fun clear() {
        cache.clear()
    }

    private fun load(type: CharacterType): SpriteAnimation? {
        return try {
            val dir = "characters/${type.assetFolder}"
            val props = Properties()
            try {
                context.assets.open("$dir/meta.properties").use { props.load(it) }
            } catch (e: IOException) {
                Log.w(TAG, "No meta.properties for ${type.id}, using defaults")
            }
            val count = (props.getProperty("frames")?.trim()?.toIntOrNull() ?: DEFAULT_FRAMES).coerceIn(1, 64)
            val fps = (props.getProperty("fps")?.trim()?.toFloatOrNull() ?: DEFAULT_FPS).coerceIn(1f, 60f)
            val rest = (props.getProperty("rest_frame")?.trim()?.toIntOrNull() ?: 0).coerceIn(0, count - 1)
            val frames = loadSheet("$dir/sheet.png", count) ?: loadFrames(dir, count)
            if (frames == null) null else SpriteAnimation(frames, fps, rest)
        } catch (e: Exception) {
            Log.e(TAG, "Could not load sprites for ${type.id}", e)
            null
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "Out of memory loading sprites for ${type.id}", e)
            null
        }
    }

    private fun decode(path: String): Bitmap? {
        return try {
            context.assets.open(path).use { BitmapFactory.decodeStream(it) }
        } catch (e: IOException) {
            null
        }
    }

    private fun loadSheet(path: String, count: Int): List<Bitmap>? {
        val sheet = decode(path) ?: return null
        if (sheet.width < count || sheet.height <= 0) return null
        val fw = sheet.width / count
        val list = ArrayList<Bitmap>(count)
        for (i in 0 until count) {
            list.add(Bitmap.createBitmap(sheet, i * fw, 0, fw, sheet.height))
        }
        return list
    }

    private fun loadFrames(dir: String, count: Int): List<Bitmap>? {
        val list = ArrayList<Bitmap>(count)
        for (i in 0 until count) {
            list.add(decode("$dir/frame_$i.png") ?: return null)
        }
        return list
    }

    private companion object {
        const val TAG = "SpriteLoader"
        const val DEFAULT_FRAMES = 6
        const val DEFAULT_FPS = 12f
    }
}

/** Emergency artwork used only when the bundled assets are missing or unreadable. */
object FallbackSprites {
    private const val SIZE = 256
    private const val FRAMES = 6

    fun create(type: CharacterType): SpriteAnimation {
        val frames = ArrayList<Bitmap>(FRAMES)
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = type.accentColor }
        val wing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() }
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A2230.toInt() }
        val rect = RectF()
        for (i in 0 until FRAMES) {
            val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val k = 0.25f + 0.75f * abs(cos(Math.PI * i / FRAMES)).toFloat()
            val half = 70f * k
            rect.set(128f - 20f - half, 70f, 128f - 20f, 150f)
            c.drawOval(rect, wing)
            rect.set(128f + 20f, 70f, 128f + 20f + half, 150f)
            c.drawOval(rect, wing)
            rect.set(100f, 70f, 156f, 190f)
            c.drawOval(rect, body)
            c.drawCircle(128f, 66f, 22f, dark)
            frames.add(bmp)
        }
        return SpriteAnimation(frames, 12f, 0)
    }
}
