package com.frag.shifted.client.gui.widgets

import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Glow
import com.frag.shifted.client.gui.Theme
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import net.minecraft.network.chat.Component

// a text field for the gui using minecraft EditBox
class TextField(hint: String, maxLength: Int = 48) {
    var x = 0
    var y = 0
    var w = 150
    val h = 18
    private var hoverT = 0f
    private val glow = Glow()
    private val box = EditBox(Minecraft.getInstance().font, 0, 0, w, 10, Component.empty()).apply {
        isBordered = false
        setMaxLength(maxLength)
        setTextColor(Theme.TEXT)
        setHint(Component.literal(hint))
    }

    var value: String
        get() = box.value
        set(v) {
            box.value = v
            box.moveCursorToEnd(false)
        }

    val focused get() = box.isFocused

    fun draw(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, dt: Float) {
        val hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h
        hoverT = Fx.approach(hoverT, if (hovered && !focused) 1f else 0f, dt, 14f)
        val gx = glow.update(mouseX, hovered, dt)
        ctx.fill(x, y, x + w, y + h, Theme.FIELD)
        Fx.hover(ctx, x, y, x + w, y + h, hoverT, gx)
        Fx.outline(ctx, x, y, x + w, y + h, if (focused) Theme.HINT else Theme.OUTLINE)
        box.x = x + 6
        box.y = y + 5
        box.width = w - 12
        box.extractRenderState(ctx, mouseX, mouseY, dt)
    }

    fun click(mx: Double, my: Double): Boolean {
        val inside = mx >= x && mx < x + w && my >= y && my < y + h
        box.isFocused = inside
        if (inside) box.onClick(MouseButtonEvent(mx, my, MouseButtonInfo(0, 0)), false)   // cursor clicks
        return inside
    }

    fun drag(event: MouseButtonEvent, dx: Double, dy: Double) = focused && box.mouseDragged(event, dx, dy)

    fun unfocus() {
        box.isFocused = false
    }

    fun keyPressed(event: KeyEvent) = focused && box.keyPressed(event)
    fun charTyped(event: CharacterEvent) = focused && box.charTyped(event)
}