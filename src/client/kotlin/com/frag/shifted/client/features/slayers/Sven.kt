package com.frag.shifted.client.features.slayers

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Location
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.animal.wolf.Wolf
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import kotlin.math.abs
import kotlin.math.hypot

// Sven Packmaster V
object Sven {

    // constants \\
    private const val RANGE = 48.0
    private const val TAG_XZ = 0.36
    private const val SAME_Y = 0.6
    private const val DEEP = 0.18
    private const val SHALLOW = 0.65
    private const val LEAVE = 1.0
    private const val POLTERAGE = 33
    private const val GLOW = 0xFF2020
    private const val SOUL = "Packmaster Soul"
    private const val STUN = "Vulnerable"
    private const val SPAWN_MS = 3000L
    private val WOLVES = listOf("Warrior Wolf", "Ranger Wolf", "Howling Wolf", "Explosive Wolf")

    // state \\
    private val pack = HashSet<Int>() // wolves' wolf ids
    private var boss = -1
    private var maxHp = 0f
    private var hidden = -1
    private var seen = false // the chief it hid in is in own sight
    private var away = 0
    private var bossAt = 0L
    private val lastId = IntArray(8) { -1 }
    private val lastD = DoubleArray(8)

    // glow \\
    fun glowing(id: Int) = seen && id == hidden
    fun glowColor(id: Int) = if (glowing(id)) GLOW else -1
    fun resetGlow(id: Int) = !glowing(id) && (id in pack || (boss != -1 && id == boss)) // thank you hypixel for adding unnecessary stuff, ts is a bs

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
    }

    private fun tick() {
        val mc = Minecraft.getInstance()
        val lvl = mc.level
        val me = mc.player
        if (lvl == null || me == null || !ConfManager.config.slayers.svenHighlight || !Location.onHypixel()) {
            reset()
            return
        }
        forgetGone(lvl)
        learnPack(lvl, me.gameProfile.name() + "'s SLAYER BOSS")
        val b = lvl.getEntity(boss) as? LivingEntity ?: return
        maxHp = maxOf(maxHp, b.health)
        if (maxHp > 0f && b.health * 100 / maxHp <= POLTERAGE) {
            hidden = -1
            return
        }
        if (System.currentTimeMillis() - bossAt < SPAWN_MS || stunned(lvl, b)) {
            hidden = -1
            lastId.fill(-1)
            return
        }
        track(lvl, b)
        seen = hidden != -1 && inSight(lvl, me, hidden)
    }

    private fun reset() {
        pack.clear()
        boss = -1
        maxHp = 0f
        hidden = -1
        seen = false
        bossAt = 0L
        away = 0
        lastId.fill(-1)
    }

    private fun forgetGone(lvl: ClientLevel) {
        pack.removeIf { lvl.getEntity(it)?.isAlive != true }
        if (boss != -1 && lvl.getEntity(boss)?.isAlive != true) reset()
    }

    private fun stunned(lvl: ClientLevel, b: Entity) =
        lvl.getEntitiesOfClass(ArmorStand::class.java, b.boundingBox.inflate(0.6, 3.0, 0.6)) {
            it.customName?.string?.contains(STUN) == true
        }.isNotEmpty()

    // the pack
    private fun learnPack(lvl: ClientLevel, mine: String) {
        val me = Minecraft.getInstance().player ?: return
        val stands = ArrayList<ArmorStand>()
        val owners = ArrayList<ArmorStand>()
        val wolves = ArrayList<Wolf>()
        for (e in lvl.entitiesForRendering()) {
            if (e.distanceToSqr(me) > RANGE * RANGE) continue
            if (e is Wolf) wolves += e
            if (e is ArmorStand) {
                val n = e.customName?.string ?: continue
                if (mine in n) owners += e else if ("☠" in n) stands += e
            }
        }
        for (s in stands) {
            val n = s.customName?.string ?: continue
            val soul = SOUL in n
            if (!soul && WOLVES.none { it in n }) continue
            val w = wolves.filter { it.id !in pack && it.id != boss && s.y - it.y in 0.3..3.0 }
                .minByOrNull { sq(it.x - s.x) + sq(it.z - s.z) } ?: continue
            if (sq(w.x - s.x) + sq(w.z - s.z) >= TAG_XZ) continue
            if (owners.none { sq(it.x - w.x) + sq(it.z - w.z) < 0.5 && it.y > w.y }) continue
            if (soul) {
                if (boss == -1) {
                    boss = w.id
                    bossAt = System.currentTimeMillis()
                }
            } else {
                pack += w.id
            }
        }
    }

    // possession
    // the boss sits inside the chief it hides into
    private fun track(lvl: ClientLevel, b: Entity) {
        var c = -1
        var cd = 9.0
        for (id in pack) {
            val w = lvl.getEntity(id) ?: continue
            if (abs(w.y - b.y) >= SAME_Y) continue
            val d = hypot(w.x - b.x, w.z - b.z)
            if (d < cd) {
                cd = d
                c = id
            }
        }
        lastId.copyInto(lastId, 0, 1, 8)
        lastD.copyInto(lastD, 0, 1, 8)
        lastId[7] = c
        lastD[7] = cd
        val deep = c != -1 && lastId[6] == c && cd <= DEEP && lastD[6] <= DEEP
        val shallow = c != -1 && cd < SHALLOW && (0 until 8).count { lastId[it] == c && lastD[it] < SHALLOW } >= 5
        if ((deep || shallow) && hidden != c) {
            hidden = c
            away = 0
        }
        if (hidden != -1) {
            val w = lvl.getEntity(hidden)
            val d = if (w == null) 99.0 else hypot(w.x - b.x, w.z - b.z)
            away = if (d > LEAVE) away + 1 else 0
            if (away >= 10) hidden = -1
        }
    }

    // nothing between own camera and the chief ? it glows, else no glow through walls
    private fun inSight(lvl: ClientLevel, me: Entity, id: Int): Boolean {
        val w = lvl.getEntity(id) ?: return false
        val cam = Minecraft.getInstance().gameRenderer.mainCamera().position()
        return lvl.clip(ClipContext(cam, w.boundingBox.center, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, me)).type == HitResult.Type.MISS
    }

    private fun sq(v: Double) = v * v
}