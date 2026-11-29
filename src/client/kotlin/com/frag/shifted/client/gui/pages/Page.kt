package com.frag.shifted.client.gui.pages

import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent

// ShiftedScreen draws the frame around it and scrolls it
interface Page {
    // draws from top down, returns the bottom
    fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
             mouseX: Int, mouseY: Int, dt: Float): Int

    fun click(mx: Double, my: Double): Boolean

    fun options(): List<String> = emptyList() // option titles the search can find

    // text fields
    fun keyPressed(event: KeyEvent): Boolean = false
    fun charTyped(event: CharacterEvent): Boolean = false
    fun typing(): Boolean = false
    fun unfocus() {}
    fun drag(event: MouseButtonEvent, dx: Double, dy: Double): Boolean = false
}
