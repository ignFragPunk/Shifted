package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.sqrt

// finds boss
object BossTracker {

    private val OWNER = Regex("""^([A-Za-z0-9_]{1,16})'s? SLAYER BOSS$""")
    private val BAR = Regex("""^(?:\S+ ){0,3}(\d{1,2}:\d{2})(?:\s|$)""") // sven has words before his timer
    private val MECHANIC = Regex("""([A-Z]+(?: [A-Z]+)*) (\d+(?:\.\d+)?)s""")
    private val HEALTH = Regex("""^(?:☠\s*)?(.+?)\s+([\d.,]+[kKmM]?)(?:/([\d.,]+[kKmM]?))?❤""")
    private val ROMAN = Regex("""\s([IVX]+)$""")
    private val SPRING = Regex("""^BOOM (\d+(?:\.\d+)?)s$""") // spring tower
    private val ICHOR = Regex("""^(\d+(?:\.\d+)?)s$""") // thanks hypixel for making ts hard to track

    // timings and offsets \\
    private const val SAME_CAST_MS = 1000L
    private const val ICHOR_TICKS = 2L // ichor spawns after 1 tick
    private const val TRAIL_TICKS = 6L
    private const val ICHOR_EVERY = 14_000L
    private const val AFTER_MANIA = 2_400L
    private const val MANIA_MS = 25_700L
    private const val ICHOR_HP = 0.8 // first ichor is above 80%
    private const val MANIA_HP = 0.7 // mania 1 = 80%, mania 2 = 60%, etc...
    private const val STONEWRATH_UP = 8_000L // stonewrath are this long in the air
    private const val STONEWRATH_AFTER = 13_300L // after a mania ends, t1 has none
    private const val SPRING_STEP = 0.75 // max move between two puffs
    private const val SPRING_GAP_MS = 500L
    private const val SPRING_HEAD = 3.0
    private const val SPRING_SHOW = 4 // puffs before the box shows
    private const val SPRING_RISE = 0.33 // first puff rises 0.38
    private const val SPRING_DY = 0.7 // smoke is 1.7 over the stand
    private const val SPRING_FALL = 0.94
    private val SPRING_FRAC = doubleArrayOf(
        0.0, 0.004, 0.017, 0.037, 0.064, 0.097, 0.136, 0.179, 0.227, 0.277, 0.331, 0.387, 0.445,
        0.503, 0.561, 0.617, 0.673, 0.727, 0.777, 0.825, 0.869, 0.908, 0.941, 0.968, 0.987, 1.0,
    )
    private const val HEAD_DY = 0.6
    private const val FEET_DY = 2.4
    private const val ICHOR_DY = 1.0

    data class Boss(val id: Int, val owner: String, val name: String, val tier: String?, val hp: Double, val maxHp: Double?,
                    val clock: String, val mechanics: Map<String, Double>,
                    val ichorTimes: List<Double> = emptyList(), val barTick: Long = 0L)

    data class Mania(val id: Int, val feet: Vec3)

    class IchorGuess(val at: Long, val maybe: Boolean)

    var bosses = listOf<Boss>()
        private set
    var mine: Boss? = null
        private set
    var own: Boss? = null // only yours
        private set

    private var level: ClientLevel? = null
    private var ticks = 0
    var serverTick = 0L
        private set
    var bundled = false

    // entity ids \\
    private val owners = HashMap<Int, String>()
    private val bars = HashMap<Int, String>()
    private val healths = HashMap<Int, String>()
    private val barOf = HashMap<Int, Int>()
    private val healthOf = HashMap<Int, Int>()
    private val bodyOf = HashMap<Int, Int>()
    private val ichorEnds = HashMap<Int, Long>() // when that specific tag timer ends
    private val barTicks = HashMap<Int, Long>()

    // where and when each armorstand became visible
    private class Spawn(val x: Double, val y: Double, val z: Double, val at: Long, val tick: Long)
    private val spawns = HashMap<Int, Spawn>()

    private var bodyId = -1 // boss's body
    private var lastBody = -1 // own boss, kept when his tag is too far

    // spring towers \\
    // where and when each spawned
    private class Tower(val x: Double, val y: Double, val z: Double, val born: Long, var left: Double, var mine: Boolean = false)
    private val towers = HashMap<Int, Tower>()
    private val springTrails = ArrayList<PuffTrail>()
    private var springStart = 0L

    // ichors \\
    private class Ichor(val x: Double, val y: Double, val z: Double, val born: Long, var left: Double, var mine: Boolean = false)
    private val ichors = HashMap<Int, Ichor>()
    private var ichorDue = 0L
    private var ichorBar = -1.0
    private var ichorCast = 0L
    private var ichorFirst = false
    private var ichorBoss = -1
    private class Heart(val at: Long, val x: Double, val z: Double)
    private val hearts = ArrayDeque<Heart>()

    // mania / stonewrath timing, for the ichor prediction
    private var maniaEnd = 0L
    private var maniaBar = -1.0
    private var stonewrathAt = 0L
    private var stonewrathBar = -1.0

    fun register() {
        ClientTickEvents.END_CLIENT_TICK.register { client -> tick(client) }
        ClientEntityEvents.ENTITY_LOAD.register { e, _ ->
            if (e is ArmorStand) spawns[e.id] = Spawn(e.x, e.y, e.z, System.currentTimeMillis(), serverTick)
        }
    }

    private fun tick(client: Minecraft) {
        val lvl = client.level
        if (lvl == null || !Location.onHypixel()) return clear()
        if (lvl !== level) {
            clear() // for any new world
            level = lvl
        }
        // fallback: read every name again once a second
        if (++ticks % 20 == 0) for (e in lvl.entitiesForRendering()) e.customName?.let { nametag(e.id, it.string) }
        forget(lvl)

        bosses = owners.mapNotNull { (id, owner) -> build(lvl, id, owner) }
        val me = client.player?.name?.string
        val tagId = bosses.filter { it.owner == me }.minByOrNull { it.id }?.id ?: Aggro.adopted.takeIf { it in owners }
        val raw = bosses.firstOrNull { it.id == tagId }
        own = raw?.takeIf { it.owner == me }
        if (raw == null) bodyId = -1 // found no boss to track ¯\_(ツ)_/¯
        val id = tagId ?: -1
        // his tags can be gone for a tick when he is far
        if (id != ichorBoss && (id != -1 || (owners[ichorBoss] ?: me) != me)) {
            ichorCast = 0L
            ichorFirst = false
            ichorBoss = id
            maniaEnd = 0L
            maniaBar = -1.0
            stonewrathAt = 0L
            stonewrathBar = -1.0
            ichorDue = 0L
            ichorBar = -1.0
            bodyId = -1
            ichors.values.forEach { it.mine = false }
            towers.values.forEach { it.mine = false }
            springTrails.clear()
            Hounds.reset()
        }
        raw?.let {
            lvl.getEntity(it.id)?.let { tag -> body(lvl, tag) }
            tower(lvl, it)
            ichor(lvl, it)
        }
        mine = raw?.let { mechanics(it) }
    }

    fun owners(): Map<Int, String> = owners

    private fun forget(lvl: ClientLevel) {
        for (map in listOf(owners, bars, healths, ichorEnds, barTicks)) map.keys.removeIf { lvl.getEntity(it) == null }
        for (latch in listOf(barOf, healthOf, bodyOf)) latch.keys.removeIf { it !in owners }
        towers.keys.removeIf { lvl.getEntity(it) == null }
        ichors.keys.removeIf { lvl.getEntity(it) == null }
        spawns.keys.removeIf { lvl.getEntity(it) == null }
    }

    private fun clear() {
        owners.clear()
        bars.clear()
        ichorEnds.clear()
        barTicks.clear()
        barOf.clear()
        healthOf.clear()
        bodyOf.clear()
        healths.clear()
        bosses = emptyList()
        mine = null
        own = null
        towers.clear()
        springTrails.clear()
        spawns.clear()
        springStart = 0L
        ichors.clear()
        ichorDue = 0L
        ichorBar = -1.0
        ichorCast = 0L
        ichorFirst = false
        ichorBoss = -1
        Hounds.reset()
        bodyId = -1
        lastBody = -1
    }

    // a name arrived [packet] or was read again [fallback]
    fun nametag(id: Int, raw: String) {
        val text = raw.replace(Sidebar.COLOR, "").trim()
        Assist.nametag(id, text)
        owners.remove(id)
        val old = bars.remove(id)
        healths.remove(id)
        val owner = OWNER.matchEntire(text)
        val spring = SPRING.matchEntire(text)
        val ichor = ICHOR.matchEntire(text)
        when {
            owner != null -> owners[id] = owner.groupValues[1]
            BAR.containsMatchIn(text) -> {
                bars[id] = text
                if (text != old) barTicks[id] = serverTick
                if (old != null && "ICHOR " in old && "ICHOR " !in text) ichorEnds[id] = serverTick
            }
            spring != null -> {
                val secs = spring.groupValues[1].toDouble()
                val t = towers[id]
                if (t != null) t.left = secs
                else spawns[id]?.let { towers[id] = Tower(it.x, it.y, it.z, it.at, secs) }
            }
            ichor != null && isIchor(id) -> {
                val secs = ichor.groupValues[1].toDouble()
                val i = ichors[id]
                if (i != null) i.left = secs
                else spawns[id]?.let { ichors[id] = Ichor(it.x, it.y, it.z, it.tick, secs) }
            }
            '❤' in text -> healths[id] = text
        }
    }

    private fun build(lvl: ClientLevel, ownerId: Int, owner: String): Boss? {
        val tag = lvl.getEntity(ownerId) ?: return null
        val barId = stand(lvl, tag, ownerId, bars, barOf)
        val bar = bars[barId] ?: return null
        val health = healths[stand(lvl, tag, ownerId, healths, healthOf)]?.let { HEALTH.find(it) }
        val clock = BAR.find(bar)!!.groupValues[1]
        val mechanics = MECHANIC.findAll(bar.substring(clock.length))
            .associate { it.groupValues[1] to it.groupValues[2].toDouble() }
        val fullName = health?.groupValues?.get(1) ?: "Slayer boss"
        val tier = ROMAN.find(fullName)?.groupValues?.get(1)
        return Boss(
            id = ownerId,
            owner = owner,
            name = if (tier != null) fullName.removeSuffix(" $tier") else fullName,
            tier = tier,
            hp = health?.let { num(it.groupValues[2]) } ?: 0.0,
            maxHp = health?.groupValues?.get(3)?.takeIf { it.isNotEmpty() }?.let { num(it) },
            clock = clock,
            mechanics = mechanics,
            barTick = barTicks[barId] ?: serverTick,
        )
    }

    private fun stand(lvl: ClientLevel, tag: Entity, ownerId: Int, tags: Map<Int, String>, latch: HashMap<Int, Int>): Int? {
        latch[ownerId]?.let { if (it in tags && lvl.getEntity(it) != null) return it }
        val id = tags.keys.mapNotNull { id -> lvl.getEntity(id)?.let { id to it } }
            .filter { (_, e) -> abs(e.x - tag.x) < 0.8 && abs(e.z - tag.z) < 0.8 && abs(e.y - tag.y) < 3.0 }
            .minByOrNull { (_, e) -> d2(e, tag.x, tag.z) }?.first ?: return null
        latch[ownerId] = id
        return id
    }

    // 6,7 -> 67
    private fun num(s: String): Double {
        val n = s.replace(",", "")
        val mult = when (n.last().lowercaseChar()) {
            'k' -> 1e3
            'm' -> 1e6
            else -> 1.0
        }
        return (if (mult == 1.0) n else n.dropLast(1)).toDouble() * mult
    }

    private fun mechanics(b: Boss): Boss {
        val spring = towers.values.filter { it.mine }.minOfOrNull { it.left }
        val ichorTimes = ichors.values.filter { it.mine }.map { it.left }.sorted()
        val rest = b.mechanics - "KILLER SPRING" - "ICHOR"
        val hounds = Hounds.alive().takeIf { it > 0 }?.let { "CLOTGOYLES" to it.toDouble() }
        val found = listOfNotNull(spring?.let { "KILLER SPRING" to it }, ichorTimes.firstOrNull()?.let { "ICHOR" to it }, hounds)
        return b.copy(mechanics = rest + found, ichorTimes = ichorTimes)
    }

    // boss body \\
    private fun body(lvl: ClientLevel, tag: Entity) {
        if (lvl.getEntity(bodyId) != null) return // keep it while it exists, dying is included too
        bodyId = bodyUnder(lvl, tag)?.id ?: -1
        if (own != null && bodyId != -1) lastBody = bodyId
    }

    // body under nametag
    fun bodyUnder(lvl: ClientLevel, tag: Entity): LivingEntity? {
        bodyOf[tag.id]?.let { lvl.getEntity(it) as? LivingEntity }?.let { return it }
        val rift = Location.inRift()
        return (lvl.entitiesForRendering()
            .filter {
                it is LivingEntity && it !is ArmorStand && it.id !in bodyOf.values &&
                        (if (rift) it is Player && it.gameProfile.name().trim() == "Bloodfiend" else it !is Player) &&
                        abs(it.x - tag.x) < 1.2 && abs(it.z - tag.z) < 1.2 && tag.y - it.y in 0.5..(if (rift) 4.0 else 6.0) // for eman cuz tall
            }
            .minWithOrNull(compareBy({ it.customName?.string != "Dinnerbone" }, { d2(it, tag.x, tag.z) })) as? LivingEntity) // get only the boss
            ?.also { bodyOf[tag.id] = it.id }
    }

    fun atMyBoss(x: Double, y: Double, z: Double, within: Double): Boolean {
        val lvl = level ?: return false
        val body = lvl.getEntity(bodyId)
        if (body == null) { // body not found, fall back to the name tag
            val me = mine ?: return false
            val tag = lvl.getEntity(me.id) ?: return false
            val near = closest(lvl, x, y + HEAD_DY, z)
            return near == me.id && d3(tag, x, y + HEAD_DY, z) < within * within
        }
        val nearest = lvl.players().filter { it.gameProfile.name().trim() == "Bloodfiend" }
            .minByOrNull { toBody(it, x, y, z) } ?: return false
        return nearest.id == bodyId && toBody(body, x, y, z) < within * within
    }

    private fun toBody(e: Entity, x: Double, y: Double, z: Double): Double {
        val box = e.boundingBox.move(e.positionCodec.base.subtract(e.position()))
        return box.distanceToSqr(Vec3(x, y, z))
    }

    fun myBossUp(): Boolean {
        val me = Minecraft.getInstance().player?.name?.string ?: return false
        if (me !in owners.values) return false
        val body = level?.getEntity(bodyId) as? LivingEntity ?: return true
        return !body.isDeadOrDying
    }

    fun isBody(id: Int) = id == lastBody

    fun bossBody() = (level?.getEntity(bodyId) as? LivingEntity)?.takeIf { !it.isDeadOrDying }

    fun feet(): Vec3? {
        val lvl = level ?: return null
        lvl.getEntity(bodyId)?.let { return it.position() }
        val tag = mine?.let { lvl.getEntity(it.id) } ?: return null
        return tag.position().subtract(0.0, FEET_DY, 0.0)
    }

    fun otherManias(): List<Mania> {
        val lvl = level ?: return emptyList()
        return bosses.filter { it.id != mine?.id && "MANIA" in it.mechanics }
            .mapNotNull { b -> lvl.getEntity(b.id)?.let { Mania(b.id, it.position().subtract(0.0, FEET_DY, 0.0)) } }
    }

    private fun isIchor(id: Int): Boolean {
        val s = spawns[id] ?: return false
        return spawns.any { (other, o) ->
            other != id && abs(o.x - s.x) < 0.3 && abs(o.z - s.z) < 0.3 && s.y - o.y in 1.5..3.5 && abs(o.at - s.at) < 300
        }
    }

    private fun ichor(lvl: ClientLevel, me: Boss) {
        val now = System.currentTimeMillis()
        val mb = me.mechanics["MANIA"]
        if (mb != null && mb != maniaBar) maniaEnd = now + (mb * 1000).toLong()
        maniaBar = mb ?: -1.0
        val sb = me.mechanics["STONEWRATH"]
        if (sb != null && sb != stonewrathBar) stonewrathAt = now + (sb * 1000).toLong()
        stonewrathBar = sb ?: -1.0
        val bar = me.mechanics["ICHOR"]
        if (bar != null && ichorBar < 0) {
            ichorFirst = if (me.maxHp != null) me.hp > me.maxHp * ICHOR_HP else ichorCast == 0L
            ichorCast = now + (bar * 1000).toLong()
        }
        ichorBar = bar ?: -1.0
        barOf[me.id]?.let { ichorEnds.remove(it) }?.let { ichorDue = it }
        if (ichorDue == 0L || serverTick < ichorDue + ICHOR_TICKS) return
        val tag = lvl.getEntity(me.id) ?: return
        val near = ichors.values.filter { !it.mine && it.born - ichorDue in 0L..ICHOR_TICKS && d3(tag, it.x, it.y + ICHOR_DY, it.z) < 64.0 }
        val rival = ichorEnds.values.any { abs(it - ichorDue) <= ICHOR_TICKS } // another bar ended with ours
        if ((near.size > 1 || rival) && near.any { serverTick < it.born + TRAIL_TICKS }) return
        val best = near.singleOrNull()?.takeIf { !rival } ?: near.singleOrNull { trailOwner(lvl, it) == me.id } ?: return
        best.mine = true
        ichorDue = 0L
    }

    fun ping() {
        serverTick++
    }

    fun heart(x: Double, z: Double) {
        hearts.addLast(Heart(serverTick, x, z))
        while (serverTick - hearts.first().at > 40L) hearts.removeFirst()
    }

    // the boss an ichor's heart trail runs to
    private fun trailOwner(lvl: ClientLevel, i: Ichor): Int? {
        val near = owners.keys.mapNotNull { id -> lvl.getEntity(id)?.takeIf { d3(it, i.x, i.y + ICHOR_DY, i.z) < 64.0 }?.let { id to trail(i, it) } }
        val top = near.maxOfOrNull { it.second } ?: return null
        return near.singleOrNull { it.second == top }?.takeIf { top > 0 }?.first
    }

    // hearts leaving the ichor towards the boss
    private fun trail(i: Ichor, boss: Entity): Int {
        val bx = boss.x - i.x
        val bz = boss.z - i.z
        val len = sqrt(bx * bx + bz * bz)
        return hearts.count {
            val hx = it.x - i.x
            val hz = it.z - i.z
            val d = sqrt(hx * hx + hz * hz)
            it.at - i.born in 0L..TRAIL_TICKS && d in 0.2..1.0 && hx * bx + hz * bz > 0.99 * d * len
        }
    }

    fun nextIchor(): IchorGuess? {
        if (ichorCast == 0L) return null
        val now = System.currentTimeMillis()
        val last = ichorCast
        val m1 = mine?.let { it.maxHp == null || it.hp > it.maxHp * MANIA_HP } ?: true
        val next = when {
            last > now -> last
            ichorFirst -> if (maniaEnd > last && m1) maniaEnd + AFTER_MANIA else return null
            else -> last + ICHOR_EVERY
        }
        if (last <= now && now > next - 1_000L) return null
        if (next - stonewrathAt in 0L..STONEWRATH_UP) return IchorGuess(next, true)
        if (next < maniaEnd && next >= maniaEnd - MANIA_MS) return IchorGuess(next, true)
        return IchorGuess(next, false)
    }

    // seconds until your boss's stonewrath
    fun stonewrathIn(): Double? {
        val b = own ?: return null
        if (b.tier == "I" || "MANIA" in b.mechanics) return null
        return ((maniaEnd + STONEWRATH_AFTER - System.currentTimeMillis()) / 1000.0).takeIf { it > 0 }
    }

    fun ownIchors(): List<Entity> {
        val lvl = level ?: return emptyList()
        return ichors.filterValues { it.mine }.keys.mapNotNull { lvl.getEntity(it) }
    }

    // spring towers \\
    private fun tower(lvl: ClientLevel, me: Boss) {
        if ("KILLER SPRING" !in me.mechanics) {
            springStart = 0L
            return
        }
        if (springStart == 0L) springStart = System.currentTimeMillis()
        val tag = lvl.getEntity(me.id) ?: return
        for (t in towers.values) {
            if (t.mine || abs(t.born - springStart) > SAME_CAST_MS) continue
            if (closest(lvl, t.x, t.y + FEET_DY, t.z) == me.id && d3(tag, t.x, t.y + FEET_DY, t.z) < 9.0) t.mine = true
        }
    }

    fun puff(x: Double, y: Double, z: Double) {
        val now = System.currentTimeMillis()
        springTrails.removeIf { now - it.last > SPRING_GAP_MS }
        val t = springTrails.nearestTrail(x, y, z, SPRING_STEP)
        if (t != null) {
            t.last = now
            if (t.d3(x, y, z) < 0.0001) {
                if (t.n > 1) t.landed = true
                return
            }
            if (!t.landed) t.add(x, y, z, SPRING_FRAC, SPRING_RISE)
        } else {
            springTrails += PuffTrail(x, y, z, now, atMyBoss(x, y, z, SPRING_HEAD))
        }
    }

    fun landings(): List<Vec3> {
        val now = System.currentTimeMillis()
        springTrails.removeIf { now - it.last > SPRING_GAP_MS }
        return springTrails.filter { it.mine && !it.landed && it.n in SPRING_SHOW until SPRING_FRAC.size }.mapNotNull { it.landing(SPRING_DY, SPRING_FALL) }
    }

    fun ownSprings(): List<Entity> {
        val lvl = level ?: return emptyList()
        return towers.filterValues { it.mine }.keys.mapNotNull { lvl.getEntity(it) }
    }

    // math stuff \\
    private fun closest(lvl: ClientLevel, x: Double, y: Double, z: Double): Int? =
        bosses.minByOrNull { b -> lvl.getEntity(b.id)?.let { d3(it, x, y, z) } ?: Double.MAX_VALUE }?.id

    private fun d2(e: Entity, x: Double, z: Double) = (e.x - x) * (e.x - x) + (e.z - z) * (e.z - z)

    private fun d3(e: Entity, x: Double, y: Double, z: Double): Double {
        val dx = e.x - x
        val dy = e.y - y
        val dz = e.z - z
        return dx * dx + dy * dy + dz * dz
    }
}
