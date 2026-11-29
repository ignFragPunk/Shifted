package com.frag.shifted.client.gui

import kotlin.math.roundToInt

class Glow {
    private var x = 0f
    private var wasActive = false

    fun update(mouseX: Int, active: Boolean, dt: Float): Int {
        if (active) x = if (!wasActive) mouseX.toFloat() else Fx.approach(x, mouseX.toFloat(), dt, 18f)
        wasActive = active
        return x.roundToInt()
    }
}