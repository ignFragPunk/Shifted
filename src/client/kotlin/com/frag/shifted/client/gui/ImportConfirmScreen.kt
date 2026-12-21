package com.frag.shifted.client.gui

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.gui.widgets.PageBtn
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

// asks before importing a shared config that renames items
class ImportConfirmScreen(private val cfg: Conf) : Screen(Component.literal("Import settings")) {

    private companion object {
        const val MAX_LINES = 15
        const val PW = 320
        const val BTN_W = 96
        const val BTN_GAP = 6
    }

    private val withBtn = PageBtn("With renames") { ImportFlow.finish(cfg, true) }.apply { w = BTN_W }
    private val withoutBtn = PageBtn("Without") { ImportFlow.finish(cfg, false) }.apply { w = BTN_W }
    private val cancelBtn = PageBtn("Cancel") { onClose() }.apply { w = BTN_W }
    private var last = System.nanoTime()

    override fun isPauseScreen() = false

    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        super.extractRenderState(ctx, mouseX, mouseY, delta)
        val dt = frameDt()

        val renames = cfg.items.renames.entries.toList()
        val shown = renames.take(MAX_LINES)
        val more = renames.size - shown.size
        val hint = font.split(Component.literal("This config renames items so make sure to check every rename, " +
                "a cheap item look like an expensive one in a trade"), PW - 20)
        val ph = 22 + hint.size * 10 + 8 + shown.size * 11 + (if (more > 0) 11 else 0) + 12 + 18 + 10
        val x = (width - PW) / 2
        val y = ((height - ph) / 2).coerceAtLeast(4)

        ctx.fill(x, y, x + PW, y + ph, Theme.bg(0xF0))
        Fx.outline(ctx, x, y, x + PW, y + ph, Theme.OUTLINE)
        ctx.text(font, "Import settings", x + 10, y + 8, Theme.TEXT, Theme.SHADOW)
        var ty = y + 22
        for (line in hint) {
            ctx.text(font, line, x + 10, ty, Theme.HINT, Theme.SHADOW)
            ty += 10
        }
        ty += 8
        ty = drawRenames(ctx, x, ty, shown, more)
        ty += 12
        drawButtons(ctx, x, ty, mouseX, mouseY, dt)
    }

    private fun drawRenames(ctx: GuiGraphicsExtractor, x: Int, top: Int, shown: List<Map.Entry<String, String>>, more: Int): Int {
        var ty = top
        for ((from, to) in shown) {
            ctx.text(font, "$from  →  $to", x + 14, ty, Theme.TEXT, Theme.SHADOW)
            ty += 11
        }
        if (more > 0) {
            ctx.text(font, "+$more more", x + 14, ty, Theme.HINT, Theme.SHADOW)
            ty += 11
        }
        return ty
    }

    private fun drawButtons(ctx: GuiGraphicsExtractor, x: Int, y: Int, mouseX: Int, mouseY: Int, dt: Float) {
        val bx = x + (PW - (3 * BTN_W + 2 * BTN_GAP)) / 2
        for ((i, b) in listOf(withBtn, withoutBtn, cancelBtn).withIndex()) {
            b.x = bx + i * (BTN_W + BTN_GAP)
            b.y = y
            b.draw(ctx, font, mouseX, mouseY, dt)
        }
    }

    private fun frameDt(): Float {
        val now = System.nanoTime()
        val dt = ((now - last) / 1e9f).coerceAtMost(0.1f)
        last = now
        return dt
    }

    // input \\
    override fun mouseClicked(click: MouseButtonEvent, doubled: Boolean): Boolean =
        withBtn.click(click.x(), click.y()) || withoutBtn.click(click.x(), click.y()) ||
                cancelBtn.click(click.x(), click.y()) || super.mouseClicked(click, doubled)

    // esc or cancel = nothing changes
    override fun onClose() {
        Minecraft.getInstance().gui.setScreen(ShiftedScreen())
    }
}
