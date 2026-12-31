package com.frag.shifted.client.config

import com.frag.shifted.Shifted
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Sidebar
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import java.io.StringReader
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

// loads and saves the config, and shares it
object ConfManager {

    // files \\
    private val GSON = GsonBuilder().setPrettyPrinting().create()
    private val FILE: Path = FabricLoader.getInstance().configDir.resolve("shifted.json")
    private val BACKUP: Path = FILE.resolveSibling("shifted.json.before-import")
    private val EXPORTS: Path = FabricLoader.getInstance().configDir.resolve("shifted/exports")
    private val STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
    private const val MAX_IMPORT_BYTES = 256 * 1024L
    private const val UNDO_MS = 10 * 60_000L
    private const val MAX_RENAMES = 200
    private const val MAX_RENAME_LEN = 48
    const val MIN_RENAME = 3

    var config = Conf()
        private set

    var account = AccountData()
        private set
    private var accountFile: Path? = null

    // load | save \\
    fun load() {
        if (!Files.exists(FILE)) {
            config = Conf()
            save()
            return
        }
        try {
            config = parse(Files.readString(FILE), shifted = false)
        } catch (e: Exception) {
            Shifted.LOGGER.warn("shifted.json is broken, using defaults: {}", e.message)
            backupBroken()
            config = Conf()
            save()
        }
        Theme.load(config.general, snap = true)
    }

    fun save() {
        try {
            write(FILE, GSON.toJson(config))
        } catch (e: Exception) {
            Shifted.LOGGER.error("Could not save config to shifted.json:", e)
        }
    }

    // export | import \\
    // the config as shareable text
    fun export(): String {
        val tree = GSON.toJsonTree(config).asJsonObject
        tree.getAsJsonObject("general")?.remove("lastTab")
        return GSON.toJson(tree)
    }

    fun exportFile(): Path {
        val f = EXPORTS.resolve("shifted-${LocalDateTime.now().format(STAMP)}.json")
        write(f, export())
        return f
    }

    // reads a pasted config
    fun paste(text: String): Pair<Conf?, String?> {
        if (text.length > MAX_IMPORT_BYTES) return null to "That's too big to be a Shifted config"
        // discord code blocks add ``` around it, keep only the { }
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return null to "That isn't a Shifted config"
        return try {
            val cfg = parse(text.substring(start, end + 1), shifted = true)
            cfg.general.lastTab = config.general.lastTab
            cleanRenames(cfg.items)
            cfg to null
        } catch (_: Exception) {
            null to "That isn't a Shifted config"
        }
    }

    fun checkFile(file: Path): Pair<Conf?, String?> = try {
        when {
            !Files.isRegularFile(file) -> null to "That isn't a file"
            Files.size(file) > MAX_IMPORT_BYTES -> null to "That file is too big to be a Shifted config"
            else -> paste(Files.readString(file))
        }
    } catch (_: Exception) {
        null to "Couldn't read that file"
    }

    // takes an import, broadcasts are already picked
    // takes renames too unless asked to merge them
    fun import(cfg: Conf, withRenames: Boolean): Boolean {
        val mine = config.items
        if (withRenames) {
            cfg.items.colors = (mine.colors - cfg.items.renames.keys + cfg.items.colors).toMutableMap()
            cfg.items.renames = (mine.renames + cfg.items.renames).toMutableMap()
        } else {
            cfg.items = mine
        }
        if (GSON.toJson(cfg) == GSON.toJson(config)) return false // no backup/undo if nothing has changed
        write(BACKUP, GSON.toJson(config))
        write(FILE, GSON.toJson(cfg)) // if this fails nothing changes
        config = cfg
        Theme.load(cfg.general)
        return true
    }

    fun allOff(): Boolean {
        val old = GSON.toJson(config)
        val off = GSON.fromJson(old, Conf::class.java).apply { allOff() }
        if (GSON.toJson(off) == old) return false // a second click keeps the undo
        write(BACKUP, old)
        write(FILE, GSON.toJson(off))
        config = off
        return true
    }

    fun canUndo() = System.currentTimeMillis() - BACKUP.toFile().lastModified() < UNDO_MS

    fun undo(): Boolean = try {
        val old = parse(Files.readString(BACKUP), shifted = false)
        write(FILE, GSON.toJson(old)) // if this fails the backup stays
        config = old
        Theme.load(config.general)
        Files.delete(BACKUP)
        true
    } catch (_: Exception) {
        false
    }

    // imported renames
    private fun cleanRenames(items: Conf.Items) {
        val clean = LinkedHashMap<String, String>()
        for ((k, v) in items.renames) {
            if (clean.size >= MAX_RENAMES) break
            val key = visible(k)
            val shown = visible(v)
            if (key.length in MIN_RENAME..MAX_RENAME_LEN && shown.length in 1..MAX_RENAME_LEN) clean[key] = shown
        }
        items.renames = clean
        items.colors = items.colors.filterKeys { it in clean }.mapValues { it.value and 0xFFFFFF }.toMutableMap()
    }

    private fun visible(s: String) = s.replace(Sidebar.COLOR, "")
        .filter { !Character.isISOControl(it) && Character.getType(it) != Character.FORMAT.toInt() }
        .trim()

    // account data \\
    // stored using public uuid
    fun loadAccount() {
        val f = FabricLoader.getInstance().configDir.resolve("shifted/accounts/${Minecraft.getInstance().user.profileId}.json")
        accountFile = f
        account = try {
            if (Files.exists(f)) GSON.fromJson(Files.readString(f), AccountData::class.java) ?: AccountData() else AccountData()
        } catch (e: Exception) {
            Shifted.LOGGER.warn("Account data broken, starting fresh {}", e.message)
            AccountData()
        }
    }

    fun saveAccount() {
        val f = accountFile ?: return
        try {
            write(f, GSON.toJson(account))
        } catch (e: Exception) {
            Shifted.LOGGER.warn("Could not save account data", e)
        }
    }

    // files \\
    // load + import
    private fun parse(text: String, shifted: Boolean): Conf {
        val reader = JsonReader(StringReader(text)).apply { strictness = Strictness.STRICT }
        val tree = JsonParser.parseReader(reader)
        require(tree.isJsonObject) { "Not a JSON object" }
        if (shifted) require(tree.asJsonObject.has("configVer")) { "no config version" }
        removeNulls(tree)
        val cfg = GSON.fromJson(tree, Conf::class.java)
        cfg.locker()
        return cfg
    }

    private fun removeNulls(e: JsonElement) {
        if (!e.isJsonObject) return
        val obj = e.asJsonObject
        for (key in obj.keySet().toList()) {
            val v = obj.get(key)
            if (v.isJsonNull) obj.remove(key) else removeNulls(v)
        }
    }

    private fun backupBroken() {
        try {
            Files.move(FILE, FILE.resolveSibling("shifted.json.broken-${System.currentTimeMillis()}"), REPLACE_EXISTING)
        } catch (_: Exception) {
        }
    }

    // write to a temp file
    private fun write(file: Path, text: String) {
        Files.createDirectories(file.parent)
        val tmp = file.resolveSibling("${file.fileName}.tmp")
        Files.writeString(tmp, text)
        try {
            Files.move(tmp, file, REPLACE_EXISTING, ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tmp, file, REPLACE_EXISTING)
        }
    }
}
