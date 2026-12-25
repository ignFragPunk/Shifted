package com.frag.shifted.client.hud

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.Bloodfiend
import com.frag.shifted.client.features.vampire.BossTracker
import com.frag.shifted.client.features.vampire.ManiaWarning
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Location
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import java.util.Locale

// one mechanic of boss and its timer
class MechanicHud(private val m: Bloodfiend.Mechanic) : ShiftedHud {

    private companion object {
        const val SOON = 1.5
        const val PREVIEW = 6.0
    }

    private val mc get() = Minecraft.getInstance()
    private val bosses get() = ConfManager.config.bosses

    // position \\
    private val spot get() = bosses.spots.getOrPut(m.key) { Conf.Spot(m.x, m.y, m.scale) }
    private val half get() = width() * scale / 2f / mc.window.guiScaledWidth

    override val name = m.label
    override val showName = false
    override var scale: Float
        get() = spot.scale
        set(v) { spot.scale = v }
    override var posX: Float
        get() = spot.x - half
        set(v) { spot.x = v + half }
    override var posY: Float
        get() = spot.y
        set(v) { spot.y = v }

    private val shown get() = bosses.hud && m.key !in bosses.hidden

    override fun enabled() = Location.onHypixel() && Location.inRift() && ((shown && left() != null) || predicted() != null)

    private fun left() = BossTracker.mine?.mechanics?.get(m.key)

    private fun predicted(): String? {
        // phase skip timer
        if (m.key == "STONEWRATH") return BossTracker.stonewrathIn()?.takeIf { ConfManager.config.skip.on }?.let { num(it) + "s" }
        if (m.key != "ICHOR" || !shown || bosses.ichorPredict == 0 || BossTracker.mine?.tier != "V") return null
        val g = BossTracker.nextIchor() ?: return null
        val secs = (g.at - System.currentTimeMillis()) / 1000.0
        if (secs > bosses.ichorPredict) return null
        return num(secs.coerceAtLeast(0.0)) + "s" + if (g.maybe) "?" else ""
    }

    private fun text(): String {
        if (left() == null) predicted()?.let { return if (m.key == "ICHOR") "${m.label} spawning in $it" else "${m.label} in $it" }
        val secs = left() ?: if (m.key == "CLOTGOYLES") 3.0 else PREVIEW
        if (m.key == "CLOTGOYLES") return "${m.label}: ${secs.toInt()}"
        if (m.key == "ICHOR") {
            val times = BossTracker.mine?.ichorTimes.orEmpty()
            if (times.size > 1) return "${m.label} " + times.joinToString(" · ") { "${num(it)}s" }
        }
        if (m.key != "MANIA") return "${m.label} ${num(secs)}s"
        val full = if (left() == null) 25.7 else maxOf(ManiaWarning.length, secs)
        val base = "${m.label} ${num(secs)}/${num(full)}s"
        return if (ManiaWarning.active()) "$base · LAST RING SAFE" else base
    }

    // the prediction
    private fun suffix(): String? = if (left() == null || m.key != "ICHOR") null else predicted()?.let { " · next in $it" }

    private fun color(): Int {
        if (left() == null && m.key == "ICHOR" && predicted() != null) return Theme.HUD_HINT
        val secs = left() ?: PREVIEW
        return when {
            m.key == "MANIA" && ManiaWarning.active() -> if (secs <= 1.0 && blink()) 0xFFFFFFFF.toInt() else Theme.READY
            secs <= SOON && m.key != "CLOTGOYLES" && m.key != "IMPEL" && blink() -> 0xFFFFFFFF.toInt()
            else -> Theme.OPAQUE or (bosses.colors[m.key] ?: m.color)
        }
    }

    private fun num(v: Double) = String.format(Locale.ROOT, "%.1f", v)

    private fun blink() = System.currentTimeMillis() / 150 % 2 == 0L

    override fun width() = mc.font.width(text()) + (suffix()?.let { mc.font.width(it) } ?: 0)

    override fun height() = 9

    override fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int) {
        val t = text()
        ctx.text(mc.font, t, x, y, color())
        suffix()?.let { ctx.text(mc.font, it, x + mc.font.width(t), y, Theme.HUD_HINT) }
    }
}
