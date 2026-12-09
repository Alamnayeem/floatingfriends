package com.floatingfriends.characters

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Movie
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

/** Installs offline character packs from an intentionally small, safe ZIP format. */
class CharacterPackManager(context: Context) {
    private val app = context.applicationContext
    private val root = File(app.filesDir, "characters").apply { mkdirs() }

    data class Pack(val definition: CharacterDefinition, val directory: File, val preview: File)

    /** Extracts and validates to a private staging folder. No files are installed until [install]. */
    fun preview(zip: File): Pack {
        require(zip.isFile && zip.length() in 1..MAX_ZIP_BYTES) { "ZIP must be smaller than 20 MB" }
        val stage = File(app.cacheDir, "character-pack-${System.nanoTime()}").apply { mkdirs() }
        try {
            var total = 0L
            var entries = 0
            ZipInputStream(FileInputStream(zip)).use { input ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    entries++
                    require(entries <= MAX_ENTRIES) { "Too many files in ZIP" }
                    val name = entry.name
                    require(!entry.isDirectory && isAllowedPath(name)) { "Unsupported or unsafe ZIP path: $name" }
                    val target = File(stage, name)
                    require(target.canonicalPath.startsWith(stage.canonicalPath + File.separator)) { "Unsafe ZIP path" }
                    target.parentFile?.mkdirs()
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            require(total <= MAX_UNCOMPRESSED_BYTES) { "Uncompressed pack is too large" }
                            output.write(buffer, 0, read)
                        }
                    }
                    input.closeEntry()
                }
            }
            val manifestFile = File(stage, "manifest.json")
            require(manifestFile.isFile && manifestFile.length() <= 16_384) { "manifest.json is missing or too large" }
            val json = JSONObject(manifestFile.readText())
            val id = json.getString("id")
            require(id.matches(Regex("[a-z0-9][a-z0-9_-]{0,47}"))) { "Invalid character id" }
            require(CharacterRegistry.findById(id) == null) { "That character ID is already installed" }
            val frames = json.optInt("frames", 6).also { require(it in 1..MAX_FRAMES) { "Frames must be 1..$MAX_FRAMES" } }
            val fps = json.optDouble("fps", 12.0).toFloat().also { require(it.isFinite() && it in 1f..30f) { "FPS must be 1..30" } }
            val format = json.optString("format", "sheet")
            val sprite = json.optString("sprite", if (format == "gif") "animation.gif" else "sheet.png")
            require(sprite == "sheet.png" || sprite == "animation.gif" || sprite.matches(Regex("frame_[0-9]{1,2}\\.png"))) { "Invalid sprite filename" }
            val spriteFile = File(stage, sprite)
            require(spriteFile.isFile) { "Sprite file $sprite is missing" }
            if (format == "gif") {
                require(sprite.endsWith(".gif") && Movie.decodeFile(spriteFile.absolutePath) != null) { "GIF cannot be decoded" }
            } else {
                if (sprite == "sheet.png") {
                    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(spriteFile.absolutePath, options)
                    require(options.outWidth in frames..MAX_DIMENSION && options.outHeight in 1..MAX_DIMENSION) { "Invalid sprite sheet dimensions" }
                    require(options.outWidth % frames == 0) { "Sheet width must divide evenly by frames" }
                } else {
                    for (i in 0 until frames) {
                        val file = File(stage, "frame_$i.png")
                        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        require(file.isFile) { "Missing frame_$i.png" }
                        BitmapFactory.decodeFile(file.absolutePath, bounds)
                        require(bounds.outWidth in 1..MAX_DIMENSION && bounds.outHeight in 1..MAX_DIMENSION) { "Invalid frame dimensions" }
                    }
                }
            }
            val previewFile = if (format == "gif") spriteFile else if (sprite == "sheet.png") spriteFile else File(stage, "frame_0.png")
            val definition = CharacterDefinition(
                id = id, displayName = json.getString("name").also { require(it.isNotBlank() && it.length <= 60) },
                description = json.optString("description", "Local character pack").take(160), assetFolder = id,
                speedFactor = json.optDouble("speed", 1.0).toFloat().also { require(it.isFinite() && it in 0.25f..3f) },
                sizeFactor = json.optDouble("size", 1.0).toFloat().also { require(it.isFinite() && it in 0.4f..2f) },
                orientsToHeading = json.optBoolean("orientsToHeading", false),
                tapAction = runCatching { TapAction.valueOf(json.optString("tapAction", "CHANGE_DIRECTION")) }.getOrDefault(TapAction.CHANGE_DIRECTION),
                specialTurns = json.optInt("specialTurns", 1).coerceIn(0, 5),
                accentColor = json.optString("accentColor", "#FF8A3D").removePrefix("#").toLong(16).let { (0xFF000000L or it).toInt() }
            )
            // Store animation metadata next to the files for SpriteLoader.
            File(stage, "pack.properties").writeText("frames=$frames\nfps=$fps\nrest_frame=${json.optInt("restFrame", 0).coerceIn(0, frames - 1)}\nformat=$format\nsprite=$sprite\n")
            return Pack(definition, stage, previewFile)
        } catch (e: Exception) {
            stage.deleteRecursively()
            throw e
        }
    }

    fun install(pack: Pack): Boolean {
        require(CharacterRegistry.findById(pack.definition.id) == null) { "Character ID is already installed" }
        val destination = File(root, pack.definition.id)
        require(!destination.exists()) { "Character files already exist" }
        check(pack.directory.renameTo(destination)) { "Could not save character files" }
        if (!CharacterRegistry.register(pack.definition)) {
            destination.deleteRecursively()
            return false
        }
        return true
    }

    fun delete(id: String): Boolean {
        require(!BUILT_INS.contains(id)) { "Built-in characters cannot be deleted" }
        val removed = File(root, id).deleteRecursively()
        CharacterRegistry.unregister(id)
        return removed
    }

    fun installedIds(): Set<String> = root.listFiles()?.filter { it.isDirectory }?.map { it.name }?.toSet() ?: emptySet()

    companion object {
        private const val MAX_ZIP_BYTES = 20L * 1024 * 1024
        private const val MAX_UNCOMPRESSED_BYTES = 40L * 1024 * 1024
        private const val MAX_ENTRIES = 70
        private const val MAX_FRAMES = 48
        private const val MAX_DIMENSION = 2048
        private val BUILT_INS = setOf("butterfly", "bird", "bee", "ladybug")
        private fun isAllowedPath(path: String): Boolean =
            path == "manifest.json" || path == "sheet.png" || path == "animation.gif" ||
                path.matches(Regex("frame_[0-9]{1,2}\\.png"))

        /** Register installed local packs before UI/service uses the registry. */
        fun registerInstalled(context: Context) {
            val root = File(context.applicationContext.filesDir, "characters")
            root.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
                try {
                    val p = java.util.Properties().apply { File(dir, "pack.properties").inputStream().use(::load) }
                    val j = JSONObject(File(dir, "manifest.json").readText())
                    val id = j.getString("id")
                    if (id == dir.name && CharacterRegistry.findById(id) == null) {
                        CharacterRegistry.register(CharacterDefinition(
                            id, j.getString("name"), j.optString("description", "Local character pack"), id,
                            j.optDouble("speed", 1.0).toFloat(), j.optDouble("size", 1.0).toFloat(),
                            j.optBoolean("orientsToHeading", false),
                            runCatching { TapAction.valueOf(j.optString("tapAction", "CHANGE_DIRECTION")) }.getOrDefault(TapAction.CHANGE_DIRECTION),
                            j.optInt("specialTurns", 1).coerceIn(0, 5),
                            j.optString("accentColor", "#FF8A3D").removePrefix("#").toLong(16).let { (0xFF000000L or it).toInt() }
                        ))
                    }
                } catch (e: Exception) { Log.w("CharacterPacks", "Ignoring invalid installed pack ${dir.name}", e) }
            }
        }
    }
}

/** Remove a user-installed definition after its local files are removed. */
fun CharacterRegistry.unregister(id: String) {
    if (id !in setOf("butterfly", "bird", "bee", "ladybug")) {
        // Registry intentionally exposes a narrow removal operation for local packs only.
        CharacterRegistry.removeLocal(id)
    }
}
