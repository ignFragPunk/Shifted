package com.frag.shifted.client.hud

import com.frag.shifted.Shifted
import com.frag.shifted.client.features.vampire.Bloodfiend
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor

object HudManager {
    val all: List<ShiftedHud> = listOf(UbikHud, BossRateHud) + Bloodfiend.MECHANICS.map { MechanicHud(it) }

    fun register() {
        HudElementRegistry.addLast(Shifted.id("huds")) { ctx, _ ->
            val mc = Minecraft.getInstance()
            if (mc.player == null || mc.gui.hud.isHidden) return@addLast
            for (hud in all) if (hud.enabled()) drawAt(ctx, hud)
            Toasts.draw(ctx)
        }
    }

    fun w(hud: ShiftedHud) = (hud.width() * hud.scale).toInt()
    fun h(hud: ShiftedHud) = (hud.height() * hud.scale).toInt()

    fun screenPos(hud: ShiftedHud): Pair<Int, Int> {
        val win = Minecraft.getInstance().window
        val sw = win.guiScaledWidth
        val sh = win.guiScaledHeight
        val x = (sw * hud.posX).toInt().coerceIn(0, maxOf(0, sw - w(hud)))
        val y = (sh * hud.posY).toInt().coerceIn(0, maxOf(0, sh - h(hud)))
        return Pair(x, y)
    }

    fun drawAt(ctx: GuiGraphicsExtractor, hud: ShiftedHud) {
        val (x, y) = screenPos(hud)
        ctx.pose().pushMatrix()
        ctx.pose().translate(x.toFloat(), y.toFloat())
        ctx.pose().scale(hud.scale, hud.scale)
        hud.draw(ctx, 0, 0)
        ctx.pose().popMatrix()
    }
}