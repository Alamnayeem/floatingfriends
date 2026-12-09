package com.floatingfriends.animation

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.floatingfriends.characters.CharacterDefinition
import com.floatingfriends.characters.CharacterRegistry
import java.io.File
import java.io.IOException
import java.util.Properties
import kotlin.math.abs
import kotlin.math.cos

/** Looping artwork; GIF frames are rendered by Movie to preserve its native per-frame timing. */
class SpriteAnimation(val frames: List<Bitmap>, val fps: Float, val restFrame: Int, val movie: Movie? = null)

class SpriteLoader(private val context: Context) {
    private val cache = HashMap<String, SpriteAnimation>()
    fun get(definition: CharacterDefinition): SpriteAnimation = cache.getOrPut(definition.id) { load(definition) ?: FallbackSprites.create(definition) }
    fun get(id: String): SpriteAnimation = get(CharacterRegistry.findById(id) ?: error("Unknown character: $id"))
    fun clear() { cache.values.forEach { it.frames.forEach { bmp -> if (!bmp.isRecycled) bmp.recycle() } }; cache.clear() }

    private fun load(def: CharacterDefinition): SpriteAnimation? = try {
        val local = File(context.filesDir, "characters/${def.id}")
        val props = Properties()
        val localProps = File(local, "pack.properties")
        if (localProps.isFile) localProps.inputStream().use(props::load)
        else try { context.assets.open("characters/${def.assetFolder}/meta.properties").use(props::load) } catch (_: IOException) { }
        val count = (props.getProperty("frames")?.toIntOrNull() ?: DEFAULT_FRAMES).coerceIn(1, 48)
        val fps = (props.getProperty("fps")?.toFloatOrNull() ?: DEFAULT_FPS).coerceIn(1f, 30f)
        val rest = (props.getProperty("rest_frame")?.toIntOrNull() ?: 0).coerceIn(0, count - 1)
        val format = props.getProperty("format")
        if (format == "gif") {
            val file = File(local, props.getProperty("sprite", "animation.gif"))
            val movie = if (file.isFile) Movie.decodeFile(file.absolutePath) else null
            if (movie != null) return SpriteAnimation(emptyList(), fps, rest, movie)
        }
        val sheetFile = File(local, "sheet.png")
        val frames = if (sheetFile.isFile) loadSheet(BitmapFactory.decodeFile(sheetFile.absolutePath), count)
            else loadFrames(local, "characters/${def.assetFolder}", count)
        if (frames != null) SpriteAnimation(frames, fps, rest) else null
    } catch (e: Exception) { Log.e(TAG, "Could not load sprites for ${def.id}", e); null }
      catch (e: OutOfMemoryError) { Log.e(TAG, "Out of memory loading sprites for ${def.id}", e); null }

    private fun loadSheet(sheet: Bitmap?, count: Int): List<Bitmap>? {
        if (sheet == null) return null
        if (sheet.width < count || sheet.width % count != 0) { sheet.recycle(); return null }
        val fw = sheet.width / count
        return try { List(count) { Bitmap.createBitmap(sheet, it * fw, 0, fw, sheet.height) } } finally { sheet.recycle() }
    }
    private fun loadFrames(local: File, assetDir: String, count: Int): List<Bitmap>? {
        val result = ArrayList<Bitmap>(count)
        for (i in 0 until count) {
            val localFile = File(local, "frame_$i.png")
            val bitmap = if (localFile.isFile) BitmapFactory.decodeFile(localFile.absolutePath) else try {
                context.assets.open("$assetDir/frame_$i.png").use(BitmapFactory::decodeStream)
            } catch (_: IOException) { null }
            if (bitmap == null) { result.forEach { it.recycle() }; return null }
            result.add(bitmap)
        }
        return result
    }
    private companion object { const val TAG = "SpriteLoader"; const val DEFAULT_FRAMES = 6; const val DEFAULT_FPS = 12f }
}

object FallbackSprites {
    private const val SIZE = 256
    fun create(type: CharacterDefinition): SpriteAnimation {
        val frames = ArrayList<Bitmap>(6)
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = type.accentColor }
        val wing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() }
        val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2A2230.toInt() }
        val rect = RectF()
        for (i in 0 until 6) {
            val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp); val k = 0.25f + 0.75f * abs(cos(Math.PI * i / 6)).toFloat(); val half = 70f * k
            rect.set(108f-half,70f,108f,150f); c.drawOval(rect,wing); rect.set(148f,70f,148f+half,150f); c.drawOval(rect,wing)
            rect.set(100f,70f,156f,190f); c.drawOval(rect,body); c.drawCircle(128f,66f,22f,dark); frames.add(bmp)
        }
        return SpriteAnimation(frames, 12f, 0)
    }
}
