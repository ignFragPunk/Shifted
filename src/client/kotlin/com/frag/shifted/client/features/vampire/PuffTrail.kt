package com.frag.shifted.client.features.vampire

import net.minecraft.world.phys.Vec3

internal fun List<PuffTrail>.nearestTrail(x: Double, y: Double, z: Double, reach: Double) =
    filter { it.d3(x, y, z) < reach * reach }.minByOrNull { it.d3(x, y, z) }

// a smoke trail of something flying, its first puffs tell where it lands
class PuffTrail(val x0: Double, val y0: Double, val z0: Double, var last: Long, val mine: Boolean) {
    var x = x0
    var y = y0
    var z = z0
    var n = 1
    var good = true
    var landed = false
    private var sx = 0.0
    private var sz = 0.0
    private var ff = 0.0

    // frac = how far along the flight each puff is, the first puff has to rise
    fun add(x: Double, y: Double, z: Double, frac: DoubleArray, rise: Double) {
        if (n == 1 && y - y0 < rise) good = false
        val f = frac[minOf(n, frac.size - 1)]
        sx += f * (x - x0)
        sz += f * (z - z0)
        ff += f * f
        n++
        this.x = x
        this.y = y
        this.z = z
    }

    fun landing(dy: Double, fall: Double): Vec3? {
        if (!good || ff <= 0.0) return null
        val x = x0 + sx / ff
        val z = z0 + sz / ff
        return Vec3(x, LandingBox.floor(x, z, y0 - dy, y0 - fall), z)
    }

    fun d3(x: Double, y: Double, z: Double): Double {
        val dx = this.x - x
        val dy = this.y - y
        val dz = this.z - z
        return dx * dx + dy * dy + dz * dz
    }
}