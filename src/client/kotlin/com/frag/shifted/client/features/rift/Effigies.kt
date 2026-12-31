package com.frag.shifted.client.features.rift

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import com.frag.shifted.client.utils.Time
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import net.minecraft.gizmos.GizmoStyle
import net.minecraft.gizmos.Gizmos
import net.minecraft.gizmos.TextGizmo
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3

// blood effigies, each gives +2 rift damage
object Effigies {
    private val ICON = Regex("""§([0-9a-f])⧯""")
    private val LEFT = Regex("""Respawn (?:(\d+)m)?(\d+)s""")

    // timings \\
    private const val RESPAWN = 20 * 60_000L
    private const val AWAY = 2_000L
    private const val SOON = 60_000L
    private const val LATE = 3_000L // still broken after its time = someone reset it
    private const val LAG = 1_500L // hypixel's timer is late by up to this

    // marker \\
    private const val NEAR = 5.0 // blocks, no marker
    private const val GROW = 0.004
    private const val WIDTH = 2.5f

    class Effigy(val pos: BlockPos) {
        var broken = false
        var back = 0L // when it spawns, 0 = unknown
        var text = ""
        var soon = false
    }

    // #1 to #6
    val all = listOf(
        BlockPos(150, 73, 95), BlockPos(193, 87, 119), BlockPos(235, 104, 147),
        BlockPos(293, 90, 134), BlockPos(262, 93, 94), BlockPos(240, 123, 118),
    ).map { Effigy(it) }

    private var level: Level? = null
    private var seenAt = 0L
    private val cfg get() = ConfManager.config.rift

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick(it) }
        LevelRenderEvents.BEFORE_GIZMOS.register { render() }
    }

    // the scoreboard has them only near chateau
    fun shown() = System.currentTimeMillis() - seenAt < AWAY

    private fun tick(mc: Minecraft) {
        val lvl = mc.level ?: return
        if (!cfg.effigies || !Location.onHypixel() || !Location.inRift()) return
        val icons = Sidebar.raw().map { ICON.findAll(it).toList() }.firstOrNull { it.size == all.size } ?: return
        val now = System.currentTimeMillis()
        val missed = lvl !== level || !shown()
        if (lvl !== level) all.forEach { it.back = 0L }
        level = lvl
        seenAt = now
        for ((e, icon) in all.zip(icons)) {
            val broken = icon.groupValues[1] == "c"
            if (broken && !e.broken) e.back = if (missed) 0L else now + RESPAWN
            if (!broken) e.back = 0L
            e.broken = broken
            if (broken) read(lvl, e, now)
        }
    }

    // the text above it, for when you didn't see it break
    private fun read(lvl: Level, e: Effigy, now: Long) {
        val m = lvl.getEntitiesOfClass(ArmorStand::class.java, AABB(e.pos).inflate(2.0))
            .firstNotNullOfOrNull { s -> s.customName?.string?.replace(Sidebar.COLOR, "")?.let { LEFT.find(it) } } ?: return
        if (m.value == e.text) return
        e.text = m.value
        val (min, sec) = m.destructured
        val back = now + ((min.toLongOrNull() ?: 0) * 60 + sec.toLong() + 1) * 1000 // it stays at 0s for 1 second
        if (back > e.back || e.back - back > LAG) e.back = back
    }

    // accent color = up, gold = soon
    private fun render() {
        if (!cfg.effigies || !cfg.effigyBox || !shown()) return
        val mc = Minecraft.getInstance()
        val me = mc.player?.position() ?: return
        val cam = mc.gameRenderer.mainCamera().position()
        for ((i, e) in all.withIndex()) {
            val left = e.back - System.currentTimeMillis()
            e.soon = e.broken && left in -LATE..if (e.soon) SOON + LAG else SOON
            val color = when {
                !e.broken -> Theme.HUD_ACCENT
                e.soon -> Theme.GOLD
                else -> continue
            }
            val mid = Vec3.atCenterOf(e.pos)
            if (mid.closerThan(me, NEAR)) continue
            Gizmos.cuboid(AABB(e.pos).inflate(GROW), GizmoStyle.stroke(color, WIDTH)).setAlwaysOnTop()
            val size = (mid.distanceTo(cam) / 10).toFloat().coerceAtLeast(1f) // same size from far away
            val text = "#${i + 1}" + if (e.soon) " ${Time.short(left.coerceAtLeast(0))}" else ""
            val style = TextGizmo.Style.forColorAndCentered(if (e.broken) color else Theme.HUD_TEXT).withScale(0.6f * size)
            Gizmos.billboardText(text, mid.add(0.0, 0.6 + 0.45 * size, 0.0), style).setAlwaysOnTop()
        }
    }
}