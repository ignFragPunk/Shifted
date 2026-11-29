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
        Minecraft.getInstance().keyboardHandler.clipboard = ConfManager.exportText()
        try {
            say("Copied to clipboard, also saved as ${ConfManager.exportToFile().fileName}", true)
        } catch (_: Exception) {
            say("Copied to clipboard (couldn't save the file)", true)
        }
    }

    fun fromClipboard() = start(ConfManager.checkImport(Minecraft.getInstance().keyboardHandler.clipboard))
    fun fromFile(file: Path) = start(ConfManager.checkFile(file))

    private fun start(result: Pair<Conf?, String?>) {
        val (cfg, error) = result
        if (cfg == null) return say(error ?: "Import failed", false)
        if (cfg.items.renames.isEmpty()) finish(cfg, false)
        else Minecraft.getInstance().gui.setScreen(ImportConfirmScreen(cfg))   // rename popup prompt
    }

    fun finish(cfg: Conf, withRenames: Boolean) {
        val n = cfg.items.renames.size
        if (!ConfManager.applyImport(cfg, withRenames)) say("That's already your config", true)
        else say(if (withRenames) "Imported, with $n item renames" else "Imported", true)
        Minecraft.getInstance().gui.setScreen(ShiftedScreen())   // fresh menu
    }

    fun undo() {
        if (ConfManager.undoImport()) say("Import undone", true) else say("Nothing to undo", false)
        Minecraft.getInstance().gui.setScreen(ShiftedScreen())
    }
}