package com.frag.shifted.client.features.vampire

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents
import net.minecraft.client.Minecraft
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.sqrt

object Hounds {

    // constants \\
    private const val STEP = 0.45
    private const val GAP_MS = 500L
    private const val HEAD = 3.0
    private const val LAND = 1.0
    private const val MIN_PUFFS = 4
    private const val FALL = 1.39
    private const val REVIVE_DIST = 0.5

    private val FRAC = doubleArrayOf(
        0.0, 0.004, 0.015, 0.032, 0.056, 0.085, 0.119, 0.157, 0.199, 0.244, 0.293, 0.343, 0.395, 0.448,
        0.502, 0.556, 0.609, 0.661, 0.711, 0.759, 0.805, 0.847, 0.885, 0.919, 0.948, 0.972, 0.989, 1.0,
    )

    private class Trail(val x0: Double, val y0: Double, val z0: Double, var last: Long, val mine: Boolean) {
        var x = x0
        var y = y0
        var z = z0
        var n = 1
        var sx = 0.0
        var sz = 0.0
        var ff = 0.0
    }

    private class Grave(var x: Double, var y: Double, var z: Double)

    private val trails = ArrayList<Trail>()
    private val mine = HashSet<Int>() // own hounds' entity ids
    private val graves = ArrayList<Grave>() // where dead clots are
    private val dying = HashMap<Int, Grave>()

    fun register() {
        ClientEntityEvents.ENTITY_LOAD.register { e, _ ->
            if (isHound(e)) onHound(e)
        }
    }

    fun isHound(e: Entity) = e is Player && e.gameProfile.name().trim() == "Clotgoyle"

    fun newBoss() {
        trails.clear()
        mine.clear()
        graves.clear()
        dying.clear()
    }

    fun onPuff(x: Double, y: Double, z: Double) {
        val now = System.currentTimeMillis()
        trails.removeIf { now - it.last > GAP_MS }
        val t = trails.filter { now - it.last <= GAP_MS && dist(it, x, y, z) < STEP }.minByOrNull { dist(it, x, y, z) }
        if (t != null) {
            val f = FRAC[minOf(t.n, FRAC.size - 1)]
            t.sx += f * (x - t.x0)
            t.sz += f * (z - t.z0)
            t.ff += f * f
            t.n++
            t.x = x
            t.y = y
            t.z = z
            t.last = now
        } else {
            trails += Trail(x, y, z, now, BossTracker.atMyBoss(x, y, z, HEAD))
        }
    }

    private fun onHound(e: Entity) {
        val now = System.currentTimeMillis()
        val t = trails.filter { now - it.last < GAP_MS && abs(it.x - e.x) < LAND && abs(it.z - e.z) < LAND && abs(it.y - e.y) < 1.5 }
            .minByOrNull { abs(it.x - e.x) + abs(it.z - e.z) }
        if (t != null) {
            if (t.mine) mine += e.id
            trails.remove(t)
            return
        }
        val g = graves.firstOrNull { abs(it.x - e.x) < REVIVE_DIST && abs(it.z - e.z) < REVIVE_DIST && e.y - it.y in 0.2..1.5 } ?: return
        mine += e.id
        graves.remove(g)
    }

    fun landings(): List<Vec3> {
        val now = System.currentTimeMillis()
        trails.removeIf { now - it.last > GAP_MS }
        return trails.filter { it.mine }.mapNotNull { landing(it) }
    }

    fun ownHounds(): List<Entity> {
        val lvl = Minecraft.getInstance().level ?: return emptyList()
        return mine.mapNotNull { lvl.getEntity(it) }.filter { (it as? LivingEntity)?.isDeadOrDying != true }
    }

    // how many hounds are alive
    fun alive(): Int {
        val lvl = Minecraft.getInstance().level ?: return 0
        mine.removeIf { id ->
            val e = lvl.getEntity(id) as? LivingEntity ?: return@removeIf true
            if (e.isDeadOrDying) dying[id] = Grave(e.x, e.y, e.z)
            e.isDeadOrDying
        }
        dying.entries.removeIf { (id, g) ->
            val e = lvl.getEntity(id)
            if (e == null) {
                graves += g
                return@removeIf true
            }
            g.x = e.x
            g.y = e.y
            g.z = e.z
            false
        }
        return mine.size
    }

    // math \\
    private fun landing(t: Trail): Vec3? {
        if (t.n < MIN_PUFFS || t.ff <= 0.0) return null
        val x = t.x0 + t.sx / t.ff
        val z = t.z0 + t.sz / t.ff
        return Vec3(x, LandingBox.floor(x, z, t.y0, t.y0 - FALL), z)
    }

    private fun dist(t: Trail, x: Double, y: Double, z: Double): Double {
        val dx = t.x - x
        val dy = t.y - y
        val dz = t.z - z
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}
