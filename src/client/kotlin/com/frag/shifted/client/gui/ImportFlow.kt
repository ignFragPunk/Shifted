package com.frag.shifted.client.gui

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import net.minecraft.client.Minecraft
import java.nio.file.Path

// export / import / undo shared by the settings
object ImportFlow {
    var status = ""
        private set
    var ok = true
        private set
    var at = 0L
        private set

    fun say(text: String, good: Boolean) {
        status = text
        ok = good
        at = System.currentTimeMillis()
    }

    fun export() {
        Minecraft.getInstance().keyboardHandler.clipboard = ConfManager.export()
        try {
            say("Copied to clipboard, also saved as ${ConfManager.exportFile().fileName}", true)
        } catch (_: Exception) {
            say("Copied to clipboard (couldn't save the file)", true)
        }
    }

    fun fromClipboard() = start(ConfManager.paste(Minecraft.getInstance().keyboardHandler.clipboard))
    fun fromFile(file: Path) = start(ConfManager.checkFile(file))

    private fun start(result: Pair<Conf?, String?>) {
        val (cfg, error) = result
        if (cfg == null) say(error ?: "Import failed", false) else askFixes(cfg)
    }

    // the click fixes are at your own risk, so they need to ask the user
    private fun askFixes(cfg: Conf) {
        val mine = ConfManager.config
        val fixes = buildList {
            if (cfg.slayers.clickOrder && !mine.slayers.clickOrder) add("Click swap order fix")
            if (cfg.bosses.impelClick && !mine.bosses.impelClick) add("Impel click fix")
        }
        // never turn off current sets
        fun set(yes: Boolean) {
            cfg.slayers.clickOrder = mine.slayers.clickOrder || yes && cfg.slayers.clickOrder
            cfg.bosses.impelClick = mine.bosses.impelClick || yes && cfg.bosses.impelClick
            askBroadcasts(cfg)
        }
        if (fixes.isEmpty()) set(false)
        else ask("This config turns on settings that change when your clicks are sent, use them at your own risk", fixes, "Turn on", "Keep off", ::set)
    }

    // show every message for broadcast
    private fun askBroadcasts(cfg: Conf) {
        val mine = ConfManager.config.broadcast
        val lines = messages(cfg.broadcast)
        fun set(yes: Boolean) {
            if (!yes) cfg.broadcast = mine
            askRenames(cfg)
        }
        if (lines.isEmpty() || lines == messages(mine)) set(false)
        else ask("This config replaces your chat broadcasts, these messages are sent to party chat automatically so make sure to check every message",
            lines, "With broadcasts", "Without", ::set)
    }

    private fun messages(bc: Conf.Broadcasts) = if (!bc.on) emptyList() else listOf(
        Triple("Spawn", bc.spawn, bc.spawnMsg),
        Triple("Mania", bc.mania, bc.maniaMsg),
        Triple("Phase fail", bc.phase, bc.phaseMsg),
        Triple("Lootshare", bc.loot, bc.lootMsg),
        Triple("Kill time", bc.time, bc.timeMsg),
    ).filter { it.second != Conf.Channel.OFF }.map { "${it.first}: ${it.third}" }

    private fun askRenames(cfg: Conf) {
        if (cfg.items.renames.isEmpty()) return finish(cfg, false)
        ask("This config renames items so make sure to check every rename, a cheap item look like an expensive one in a trade",
            cfg.items.renames.map { "${it.key}  →  ${it.value}" }, "With renames", "Without") { finish(cfg, it) }
    }

    private fun ask(text: String, lines: List<String>, yes: String, no: String, done: (Boolean) -> Unit) =
        Minecraft.getInstance().gui.setScreen(ImportConfirmScreen(text, lines, yes, no, done))

    fun finish(cfg: Conf, withRenames: Boolean) {
        val n = cfg.items.renames.size
        if (!ConfManager.import(cfg, withRenames)) say("That's already your config", true)
        else say(if (withRenames) "Imported, with $n item renames" else "Imported", true)
        Minecraft.getInstance().gui.setScreen(ShiftedScreen()) // fresh menu
    }

    fun undo() {
        if (ConfManager.undo()) say("Import undone", true) else say("Nothing to undo", false)
        Minecraft.getInstance().gui.setScreen(ShiftedScreen())
    }
}