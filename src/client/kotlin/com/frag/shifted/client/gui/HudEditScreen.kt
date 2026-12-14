package com.frag.shifted.client.gui

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.widgets.PageBtn
import com.frag.shifted.client.hud.HudManager
import com.frag.shifted.client.hud.ShiftedHud
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component
import kotlin.math.roundToInt

// drag to move and scroll to resize every hud, save keeps it, Cancel / ESC puts it back
class HudEditScreen(private val parent: Screen?) : Screen(Component.literal("Edit HUD")) {

    private val original = HudManager.all.associateWith { Triple(it.posX, it.posY, it.scale) } // for cancel
    private var dragging: ShiftedHud? = null
    private var grabX = 0.0
    private var grabY = 0.0
    private var saved = false
    private var last = System.nanoTime()

    private val saveBtn = PageBtn("Save", primary = true) { save() }.apply { w = 80 }
    private val cancelBtn = PageBtn("Cancel") { onClose() }.apply { w = 80 }

    // screen \\
    override fun init() {
        val mid = width / 2
        saveBtn.x = mid - 84
        saveBtn.y = height - 30
        cancelBtn.x = mid + 4
        cancelBtn.y = height - 30
    }

    override fun isPauseScreen() = false

    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(ctx, mouseX, mouseY, delta)
        val hot = dragging ?: hudAt(mouseX.toDouble(), mouseY.toDouble())
        for (hud in HudManager.all) drawHud(ctx, hud, hud == hot)
        ctx.centeredText(font, "Drag to move - Scroll to resize - ESC to cancel", width / 2, 10, Theme.HUD_TEXT)
        val dt = frameDt()
        saveBtn.draw(ctx, font, mouseX, mouseY, dt)
        cancelBtn.draw(ctx, font, mouseX, mouseY, dt)
    }

    private fun drawHud(ctx: GuiGraphicsExtractor, hud: ShiftedHud, hot: Boolean) {
        HudManager.drawAt(ctx, hud)
        val (x, y) = HudManager.screenPos(hud)
        Fx.outline(ctx, x - 1, y - 1, x + HudManager.w(hud) + 1, y + HudManager.h(hud) + 1,
            if (hot) Theme.ACCENT else 0x80FFFFFF.toInt())
        if (hot) {
            val size = "${(hud.scale * 100).roundToInt()}%"
            val label = if (hud.showName) "${hud.name}  $size" else size
            ctx.text(font, label, x.coerceAtMost(maxOf(0, width - font.width(label))), maxOf(0, y - 11), Theme.HUD_TEXT)
        }
    }

    private fun frameDt(): Float {
        val now = System.nanoTime()
        val dt = ((now - last) / 1e9f).coerceAtMost(0.1f)
        last = now
        return dt
    }

    // input \\
    override fun mouseClicked(click: MouseButtonEvent, doubled: Boolean): Boolean {
        if (saveBtn.click(click.x(), click.y()) || cancelBtn.click(click.x(), click.y())) return true
        if (super.mouseClicked(click, doubled)) return true
        val hud = hudAt(click.x(), click.y()) ?: return false
        val (x, y) = HudManager.screenPos(hud)
        dragging = hud
        grabX = click.x() - x
        grabY = click.y() - y
        return true
    }

    override fun mouseDragged(click: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        val hud = dragging ?: return super.mouseDragged(click, dx, dy)
        val nx = (click.x() - grabX).toInt().coerceIn(0, maxOf(0, width - HudManager.w(hud)))
        val ny = (click.y() - grabY).toInt().coerceIn(0, maxOf(0, height - HudManager.h(hud)))
        hud.posX = nx / width.toFloat()
        hud.posY = ny / height.toFloat()
        return true
    }

    override fun mouseReleased(click: MouseButtonEvent): Boolean {
        dragging = null
        return super.mouseReleased(click)
    }

    // 10% steps, 50% to 300%
    override fun mouseScrolled(mx: Double, my: Double, scrollX: Double, scrollY: Double): Boolean {
        val hud = hudAt(mx, my) ?: return super.mouseScrolled(mx, my, scrollX, scrollY)
        hud.scale = ((hud.scale + scrollY.toFloat() * 0.1f) * 10).roundToInt() / 10f
        hud.scale = hud.scale.coerceIn(0.5f, 3f)
        return true
    }

    private fun hudAt(mx: Double, my: Double): ShiftedHud? = HudManager.all.lastOrNull { hud ->
        val (x, y) = HudManager.screenPos(hud)
        mx >= x && mx < x + HudManager.w(hud) && my >= y && my < y + HudManager.h(hud)
    }

    // save / cancel
    private fun save() {
        saved = true
        ConfManager.save()
        minecraft.gui.setScreen(parent)
    }

    // esc = cancel
    override fun onClose() {
        if (!saved) for ((hud, old) in original) {
            hud.posX = old.first
            hud.posY = old.second
            hud.scale = old.third
        }
        minecraft.gui.setScreen(parent)
    }
}
