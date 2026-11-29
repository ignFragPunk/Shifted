package com.frag.shifted.client.hud

import net.minecraft.client.gui.GuiGraphicsExtractor

interface ShiftedHud {
    val name: String
    val showName: Boolean get() = true
    var posX: Float
    var posY: Float
    var scale: Float

    fun enabled(): Boolean
    fun width(): Int
    fun height(): Int
    fun draw(ctx: GuiGraphicsExtractor, x: Int, y: Int)
}
