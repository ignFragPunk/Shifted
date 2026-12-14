package com.frag.shifted.client.hud

import com.frag.shifted.Shifted
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Time
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.renderer.RenderPipelines
import java.util.Locale

object BossRateHud : ShiftedHud {
    private val PLACEHOLDER_ICON = Shifted.id("textures/gui/icons/slayer/revenant.png")
    private const val FLASH_MS = 2000L // green glow edge after a kill

    private val font get() = Minecraft.getInstance().font
    private val cfg get() = ConfManager.config.slayers

    // hud \\
    override val name = "Bosses per hour"
    override var posX: Float
        get() = cfg.hudX
        set(v) { cfg.hudX = v }
    override var posY: Float
        get() = cfg.hudY
        set(v) { cfg.hudY = v }
    override var scale: Float
        get() = cfg.hudScale
        set(v) { cfg.hudScale = v }

    override fun enabled() = cfg.hud && Location.onHypixel() && BossRate.showHud()

    override fun width() = 22 + parts().sumOf { font.width(it.first) } + 6
    override fun height() = 18

    // the line as text, color
    private fun parts(): List<Pair<String, Int>> {
        val type = BossRate.lastType ?: return listOf("Bosses per hour" to Theme.HUD_ACCENT, "  no slayer yet" to Theme.HUD_HINT)
        val name = type.display + (BossRate.tier?.let { " $it" } ?: "")
        val s = BossRate.session(type) ?: return listOf(name to Theme.HUD_ACCENT,
            (if (BossRate.startSeen) "  1 kill for /h" else "  2 kills for /h") to Theme.HUD_HINT)
        val rate = BossRate.perHour(s)
        val paused = BossRate.paused(s)
        return listOfNotNull(
            name to Theme.HUD_ACCENT,
            if (rate != null) "  ${"%.1f".format(Locale.ROOT, rate)}/h" to Theme.HUD_TEXT else "  1 more kill for /h" to Theme.HUD_HINT,
            if (paused) "  paused" to Theme.HUD_HINT else null,
            if (!BossRate.questActive) "  no quest" to Theme.HUD_HINT else null,
            "  ${s.kills} ${if (s.kills == 1) "kill" else "kills"} · ${Time.short(if (paused) s.killMs else BossRate.liveMs(s))}" to Theme.HUD_HINT,
        )
    }

    override fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int) {
        ctx.fill(x, y, x + width(), y + height(), Theme.hudBg(0xAA))
        val since = System.currentTimeMillis() - BossRate.lastKillAt
        if (since < FLASH_MS) {
            val a = (255 * (1f - since / FLASH_MS.toFloat())).toInt()
            ctx.fill(x, y, x + 2, y + height(), (a shl 24) or Theme.READY_RGB)
        }
        val type = BossRate.lastType
        val icon = if (type == null) PLACEHOLDER_ICON
        else Shifted.id("textures/gui/icons/slayer/${type.name.lowercase()}.png")
        ctx.blit(RenderPipelines.GUI_TEXTURED, icon, x + 4, y + 1, 0f, 0f, 16, 16, 16, 16, 0xFFFFFFFF.toInt())
        var tx = x + 22
        for ((str, color) in parts()) {
            ctx.text(font, str, tx, y + 5, color)
            tx += font.width(str)
        }
    }
}
