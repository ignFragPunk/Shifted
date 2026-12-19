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
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

// Sven Packmaster V
object Sven {

    // constants \\
    private const val RANGE = 48.0
    private const val TAG_XZ = 0.36
    private const val SAME_Y = 0.6
    private const val DEEP = 0.18
    private const val SHALLOW = 0.65
    private const val LEAVE = 1.0
    private const val FLY_SPD = 0.15
    private const val FLY_COS = 0.96
    private const val FLY_Y = 1.2
    private const val PREDICT_MS = 1500L
    private const val POLTERAGE = 33
    const val GLOW = 0xFF2020
    const val SOUL = "Packmaster Soul"
    private const val STUN = "Vulnerable"
    private const val SPAWN_MS = 3000L
    private const val DROP = 10
    private val WOLVES = listOf("Warrior Wolf", "Ranger Wolf", "Howling Wolf", "Explosive Wolf")
    private val MAX_HP = Regex("""/([\d,.]+)([kKmMbB]?)❤""")

    // state \\
    private val pack = HashSet<Int>() // wolves' wolf ids
    private var boss = -1
    private var bossVis = false
    private var maxHp = 0f
    private var synced = false
    private var hidden = -1
    private var predicted = -1
    private var predictedAt = 0L
    private var aimId = -1
    private var aimTicks = 0
    private var prevX = Double.NaN
    private var prevY = Double.NaN
    private var prevZ = Double.NaN
    private var away = 0
    private var bossAt = 0L
    private val lastId = IntArray(8) { -1 }
    private val lastD = DoubleArray(8)
    private val nOwn = HashMap<Int, Int>()

    // glow \\
    private fun glowId() = when {
        hidden != -1 -> hidden
        predicted != -1 -> predicted
        bossVis -> boss
        else -> -1
    }
    fun glowing(id: Int) = ConfManager.config.slayers.svenHighlight && id == glowId()
    fun glowColor(id: Int) = if (glowing(id)) GLOW else -1
    fun resetGlow(e: Entity) = e is Wolf && ConfManager.config.slayers.svenHighlight && Location.onHypixel() // thank you hypixel for adding unnecessary stuff, ts is a bs
    fun target(lvl: ClientLevel): Entity? {
        val id = when {
            hidden != -1 -> hidden
            predicted != -1 -> predicted
            else -> boss
        }
        return if (id != -1) lvl.getEntity(id) else null
    }

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { tick() }
    }

    private fun tick() {
        val mc = Minecraft.getInstance()
        val lvl = mc.level
        val me = mc.player
        val sl = ConfManager.config.slayers
        if (lvl == null || me == null || !(sl.svenHighlight || sl.svenTracer) || !Location.onHypixel()) {
            reset()
            return
        }
        forgetGone(lvl)
        learnPack(lvl, me.gameProfile.name() + "'s SLAYER BOSS")
        val b = lvl.getEntity(boss) as? LivingEntity ?: return
        bossVis = !b.isInvisible
        if (b.health > 1024f) synced = true
        maxHp = maxOf(maxHp, b.health)
        if (synced && maxHp > 0f && b.health * 100 / maxHp <= POLTERAGE) {
            hidden = -1
            predicted = -1
            return
        }
        if (System.currentTimeMillis() - bossAt < SPAWN_MS || stunned(lvl, b)) {
            hidden = -1
            predicted = -1
            aimId = -1
            aimTicks = 0
            prevX = Double.NaN
            lastId.fill(-1)
            return
        }
        track(lvl, b)
        predict(lvl, b)
    }

    private fun reset() {
        pack.clear()
        boss = -1
        bossVis = false
        maxHp = 0f
        synced = false
        hidden = -1
        predicted = -1
        aimId = -1
        aimTicks = 0
        prevX = Double.NaN
        bossAt = 0L
        away = 0
        lastId.fill(-1)
        nOwn.clear()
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
                if ("'s SLAYER BOSS" in n) owners += e else if ("☠" in n) stands += e
            }
        }
        // someone else's boss spawned on ours ? then drop their wolves
        for (id in pack + boss) {
            val w = lvl.getEntity(id) ?: continue
            val o = ownerOf(w, owners, wolves)
            val n = if (o != null && mine !in o) (nOwn[id] ?: 0) + 1 else 0
            nOwn[id] = n
            if (n < DROP) continue
            if (id == boss) {
                reset()
                break
            }
            pack -= id
            nOwn -= id
        }
        for (s in stands) {
            val n = s.customName?.string ?: continue
            val soul = SOUL in n
            if (!soul && WOLVES.none { it in n }) continue
            val w = wolves.filter { it.id !in pack && it.id != boss && s.y - it.y in 0.3..3.0 }
                .minByOrNull { sq(it.x - s.x) + sq(it.z - s.z) } ?: continue
            if (sq(w.x - s.x) + sq(w.z - s.z) >= TAG_XZ) continue
            if (ownerOf(w, owners, wolves)?.contains(mine) != true) continue
            if (soul) {
                if (boss == -1) {
                    boss = w.id
                    bossAt = System.currentTimeMillis()
                    readHP(n)?.let { maxHp = it }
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
            if (w.isInvisible || abs(w.y - b.y) >= SAME_Y) continue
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
            if (w == null || w.isInvisible) {
                hidden = -1
            } else {
                val d = hypot(w.x - b.x, w.z - b.z)
                away = if (d > LEAVE) away + 1 else 0
                if (away >= 10) hidden = -1
            }
        }
    }

    // predict where the boss will go
    private fun predict(lvl: ClientLevel, b: Entity) {
        val px = prevX
        val py = prevY
        val pz = prevZ
        prevX = b.x
        prevY = b.y
        prevZ = b.z
        if (hidden != -1 || px.isNaN()) {
            predicted = -1
            aimId = -1
            aimTicks = 0
            return
        }
        val vx = b.x - px
        val vy = b.y - py
        val vz = b.z - pz
        val spd = sqrt(vx * vx + vy * vy + vz * vz)
        val now = System.currentTimeMillis()
        if (predicted != -1 && (now - predictedAt > PREDICT_MS || lvl.getEntity(predicted)?.isInvisible != false)) predicted = -1
        if (spd == 0.0) return
        if (spd < FLY_SPD || vy >= -0.05) {
            aimId = -1
            aimTicks = 0
            return
        }
        var best = -1
        var bestCos = -1.0
        var secondCos = -1.0
        for (id in pack) {
            val w = lvl.getEntity(id) ?: continue
            if (w.isInvisible || b.y - w.y <= FLY_Y) continue
            val dx = w.x - b.x
            val dy = w.y - b.y
            val dz = w.z - b.z
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d !in 0.8..16.0) continue
            val cos = (vx * dx + vy * dy + vz * dz) / (spd * d)
            if (cos > bestCos) {
                secondCos = bestCos
                bestCos = cos
                best = id
            } else if (cos > secondCos) {
                secondCos = cos
            }
        }
        if (best != -1 && bestCos >= FLY_COS && bestCos - secondCos >= 0.25) {
            aimTicks = if (best == aimId) aimTicks + 1 else 1
            aimId = best
            if (aimTicks >= 2) {
                predicted = best
                predictedAt = now
            }
        } else {
            aimId = -1
            aimTicks = 0
        }
    }

    // which tag is right above the wolf, 2 tags on the same spot ? hypixel spawns them in the same order as the wolves
    private fun ownerOf(w: Entity, owners: List<ArmorStand>, wolves: List<Wolf>): String? {
        val near = owners.filter { it.y > w.y && sq(it.x - w.x) + sq(it.z - w.z) < 0.5 }.sortedBy { sq(it.x - w.x) + sq(it.z - w.z) }
        val a = near.getOrNull(0) ?: return null
        val d = sq(a.x - w.x) + sq(a.z - w.z)
        val tags = near.filter { sq(it.x - w.x) + sq(it.z - w.z) - d < 0.01 }.sortedBy { it.id }
        if (tags.all { it.customName?.string == a.customName?.string }) return a.customName?.string
        val twins = wolves.filter { abs(it.y - w.y) < 0.5 && sq(it.x - w.x) + sq(it.z - w.z) < 0.01 }.sortedBy { it.id }
        if (twins.size != tags.size) return null
        return tags.getOrNull(twins.indexOf(w))?.customName?.string
    }

    private fun readHP(tag: String): Float? {
        val m = MAX_HP.find(tag) ?: return null
        val v = m.groupValues[1].replace(",", "").toFloatOrNull() ?: return null
        return when (m.groupValues[2]) {
            "k", "K" -> v * 1_000f
            "m", "M" -> v * 1_000_000f
            "b", "B" -> v * 1_000_000_000f
            else -> v
        }
    }

    private fun sq(v: Double) = v * v
}