package com.frag.shifted.client.gui

import kotlin.math.roundToInt

// (light|ray|glint|glimmer|idk bro) that follows the mouse
class Glow {
    var x = 0
        private set
    var y = 0
        private set
    private var fx = 0f
    private var fy = 0f
    private var wasActive = false

    fun update(mouseX: Int, mouseY: Int, active: Boolean, dt: Float) {
        if (active) {
            fx = if (wasActive) Fx.approach(fx, mouseX.toFloat(), dt, 18f) else mouseX.toFloat()
            fy = if (wasActive) Fx.approach(fy, mouseY.toFloat(), dt, 18f) else mouseY.toFloat()
        }
        wasActive = active
        x = fx.roundToInt()
        y = fy.roundToInt()
    }
}