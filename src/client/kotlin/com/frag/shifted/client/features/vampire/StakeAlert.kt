package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.hud.Toasts
import com.frag.shifted.client.utils.Location
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.EntityHitResult

// highlights your stake when you can stake the boss
object StakeAlert {

    // constants \\
    private const val READY = 0.2 // of its max hp
    private const val UP = 5.0 // higher than this = stonewrath
    private const val SIDE = 21
    private const val LOOP = SIDE * 4
    private const val LEN = 26
    private const val LOOP_MS = 1400L

    // state \\
    private var boss: LivingEntity? = null
    private var slot = -1
    private var last = 0 // slot of the lines
    private var fade = 0f
    private var warned = -1 // boss id
    private val timer = Fx.FrameTimer()
    private val cfg get() = ConfManager.config.bosses

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick(it) }
    }

    private fun tick(mc: Minecraft) {
        slot = -1
        val me = mc.player ?: return
        val b = BossTracker.mine ?: return
        if (!cfg.stakeAlert || !Location.inRift()) return
        val ids = List(9) { id(me.inventory.getItem(it)) }
        val stake = ids.indices.filter { ids[it].endsWith("STEAK_STAKE") }.maxByOrNull { ids[it].length }
        if (stake == null && b.id != warned && mc.gui.screen() == null) {
            warned = b.id
            Toasts.show("Steak indicator", "No steak in your hotbar")
        }
        boss = find(mc, b)
        if (boss == null || stake == null) return
        slot = stake
        last = stake
    }

    // your boss if you can stake it
    private fun find(mc: Minecraft, b: BossTracker.Boss): LivingEntity? {
        val lvl = mc.level ?: return null
        val max = b.maxHp ?: return null
        if (b.hp <= 0.0 || b.hp > max * READY || "MANIA" in b.mechanics) return null
        return lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) }?.takeIf { it.y - (mc.player?.y ?: it.y) < UP }
    }

    private fun id(s: ItemStack) = s.get(DataComponents.CUSTOM_DATA)?.copyTag()?.getStringOr("id", "") ?: ""

    // boss in reach and in your crosshair
    fun aimed(): Boolean {
        val mc = Minecraft.getInstance()
        return cfg.stakeCh && slot >= 0 && mc.options.cameraType.isFirstPerson && (mc.hitResult as? EntityHitResult)?.entity === boss
    }

    fun showText() = cfg.stakeText && slot >= 0 && !aimed()

    // outlines your boss
    fun glowing(id: Int) = cfg.stakeHl && slot >= 0 && boss?.id == id
    fun glowColor(id: Int) = if (glowing(id)) Theme.HUD_ACCENT_RGB else -1

    fun draw(ctx: GuiGraphicsExtractor) {
        fade = Fx.approach(fade, if (cfg.stakeSlot && slot >= 0) 1f else 0f, timer.tick(), 12f)
        if (fade > 0f) trace(ctx, ctx.guiWidth() / 2 - 91 + last * 20, ctx.guiHeight() - 22)
        val stake = Minecraft.getInstance().player?.inventory?.getItem(last) ?: return
        if (aimed()) ctx.item(stake, (ctx.guiWidth() - 16) / 2, (ctx.guiHeight() - 16) / 2)
    }

    // two lines going around the slot, one starts at the top and one at the bottom
    private fun trace(ctx: GuiGraphicsExtractor, x: Int, y: Int) {
        val head = (System.currentTimeMillis() % LOOP_MS * LOOP / LOOP_MS).toInt()
        for (i in 0 until LEN) for (start in listOf(0, LOOP / 2)) {
            val (px, py) = point((head + start - i + LOOP) % LOOP)
            val a = (255 * fade * (1f - i / LEN.toFloat())).toInt()
            ctx.fill(x + px, y + py, x + px + 1, y + py + 1, (a shl 24) or Theme.HUD_ACCENT_RGB)
        }
    }

    private fun point(d: Int) = when {
        d < SIDE -> Pair(d, 0)
        d < SIDE * 2 -> Pair(SIDE, d - SIDE)
        d < SIDE * 3 -> Pair(SIDE * 3 - d, SIDE)
        else -> Pair(0, LOOP - d)
    }
}