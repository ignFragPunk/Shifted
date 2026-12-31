package com.frag.shifted.client.features.rift

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.LandingBox
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Buffers
import com.frag.shifted.client.utils.Location
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

// the block aotl puts you on
object TpBox {
    private val BLOCKS = Regex("""Teleport (\d+) blocks ahead""")
    private const val GROW = 0.004 // keeps the lines out of the block

    fun register() = LevelRenderEvents.COLLECT_SUBMITS.register { ctx -> render(ctx) }

    private fun render(ctx: LevelRenderContext) {
        if (!ConfManager.config.rift.tpBox || !Location.inRift()) return
        val mc = Minecraft.getInstance()
        val me = mc.player ?: return
        val blocks = range(me.mainHandItem) ?: return
        val feet = landing(me, blocks) ?: return
        val vc = Buffers(ctx.submitNodeCollector()).getBuffer(RenderTypes.lines())
        val cam = mc.gameRenderer.mainCamera().position()
        val size = 1 + 2 * GROW
        LandingBox.box(vc, ctx.poseStack().last(), cam, feet.subtract(0.0, 1 + GROW, 0.0), size, size, Theme.HUD_ACCENT)
    }

    private fun landing(me: Player, blocks: Int): Vec3? {
        var feet: BlockPos? = null
        var last = BlockPos.ZERO
        for (i in 1..blocks) {
            val aim = me.eyePosition.add(me.lookAngle.scale(i.toDouble()))
            val pos = BlockPos.containing(aim)
            if (!free(me, pos)) break
            val low = pos.below().takeIf { free(me, it) }
            if (low == null && feet != null && (ladder(me, last, pos) || pos.y > feet.y + 1 && !clear(me, aim))) break
            feet = low ?: pos
            last = pos
        }
        return feet?.let { Vec3.atBottomCenterOf(it) }
    }

    // slabs and stairs count as full blocks, ladders as air
    private fun free(me: Player, pos: BlockPos): Boolean {
        val lvl = me.level()
        val state = lvl.getBlockState(pos)
        if (!state.`is`(Blocks.LADDER) && !state.getCollisionShape(lvl, pos).isEmpty) return false
        return clear(me, Vec3.atCenterOf(pos))
    }

    // nothing between crosshair and spot
    private fun clear(me: Player, to: Vec3) =
        me.level().clip(ClipContext(me.eyePosition, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me)).type == HitResult.Type.MISS

    // ladder on the corner
    private fun ladder(me: Player, a: BlockPos, b: BlockPos) = a.y == b.y && a.x != b.x && a.z != b.z &&
            listOf(BlockPos(a.x, b.y, b.z), BlockPos(b.x, b.y, a.z)).any { me.level().getBlockState(it).`is`(Blocks.LADDER) }

    private fun range(item: ItemStack) = item.get(DataComponents.LORE)?.lines()
        ?.firstNotNullOfOrNull { BLOCKS.find(it.string) }?.groupValues?.get(1)?.toInt()
}