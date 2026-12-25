package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.hud.Toasts
import com.frag.shifted.client.utils.Chat
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.util.Mth
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import kotlin.math.atan2

// someone else's boss targets you
object Aggro {

    // text \\
    private val DIED = Regex("""^☠ You """) // boss needs a new hit after you die
    private val MECHANIC = Regex("""^Took .+ from (Impel|Twinclaws|Stonewrath|Mania)!""")
    private val IMPEL = Regex("""^Impel: """) // you get that if you joined the fight

    // constants \\
    private const val RANGE = 5.0
    private const val ANGLE = 20f
    private const val MARGIN = 20f
    private const val HOLD = 12 // ticks facing you
    private const val LEAVE = 20.0
    private const val CROWD = 8.0

    // timings \\
    private const val SWITCH_MS = 3_000L
    private const val LINGER_MS = 3_000L
    private const val LEAVE_MS = 5_000L
    private const val MANIA_MS = 1_000L

    // state \\
    private val facing = HashMap<Int, Int>()
    private val hit = HashSet<Int>()
    private val forgot = HashMap<Int, Int>()
    private val joined = HashSet<Int>() // fights you're in
    private val lastOn = HashMap<Int, Long>()
    private val heldAt = HashMap<Int, Long>()
    private var farSince = 0L
    private var maniaAt = 0L
    private var level: ClientLevel? = null

    var adopted = -1
        private set

    fun register() {
        Chat.onMessage { chat(it.trim()) }
        ClientReceiveMessageEvents.SUBTITLE.register { text ->
            if (Location.onHypixel() && IMPEL.containsMatchIn(text.string.replace(Sidebar.COLOR, ""))) join()
        }
        AttackEntityCallback.EVENT.register { player, _, hand, target, _ ->
            attack(target, player.getItemInHand(hand).hoverName.string)
            InteractionResult.PASS
        }
        ClientTickEvents.END_CLIENT_TICK.register { client -> tick(client) }
    }

    private fun chat(text: String) {
        if (DIED.containsMatchIn(text)) {
            for (id in hit) forgot[id] = Assist.hits(id)
            Assist.died()
            hit.clear()
            facing.clear()
            joined.clear()
            lastOn.clear()
            heldAt.clear()
            adopted = -1
        }
        val hurt = MECHANIC.find(text) ?: return
        if (hurt.groupValues[1] == "Mania") maniaAt = System.currentTimeMillis() else join()
    }

    // mania gives nausea
    fun nausea(id: Int) {
        if (id == Minecraft.getInstance().player?.id) maniaAt = System.currentTimeMillis()
    }

    fun needsHit(id: Int) = id in forgot

    private fun attack(target: Entity, weapon: String) {
        if (!Location.inRift()) return
        val lvl = Minecraft.getInstance().level ?: return
        Assist.probe(target)
        val boss = BossTracker.bosses.firstOrNull { b ->
            lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) } == target
        }
        if (boss != null) {
            hit += boss.id
            Assist.click(boss.id, weapon)
        }
    }

    private fun tick(client: Minecraft) {
        val lvl = client.level
        val me = client.player
        val cfg = ConfManager.config.bosses
        val bc = ConfManager.config.broadcast
        val loot = bc.on && bc.loot != Conf.Channel.OFF
        if (lvl == null || me == null || !(cfg.aggroAlert || cfg.aggroAdopt || loot) || !Location.inRift()) return clear()
        if (lvl !== level) {
            clear()
            level = lvl
        }
        val now = System.currentTimeMillis()
        Assist.tick()
        // the only boss you hit that's in mania
        val mania = BossTracker.bosses.filter { it.id in hit && "MANIA" in it.mechanics }.singleOrNull()
            ?.takeIf { BossTracker.own == null && now - maniaAt < MANIA_MS }
        for (b in BossTracker.bosses) {
            if (b.owner == me.name.string) continue
            val body = lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) }
            val dist = body?.distanceTo(me)
            val (share, bar) = if (cfg.aggroLoot) Assist.share(b, dist ?: 0f) else Assist.noShare
            val at = forgot[b.id]
            if (at != null && Assist.hits(b.id) > at) forgot.remove(b.id)
            if (b.id in forgot) {
                if (cfg.aggroAlert) {
                    if (cfg.aggroLoot && Assist.done(b)) {
                        toast(b, listOf("you died · hit it again for lootshare" to Theme.DANGER), edge = Theme.DANGER)
                    } else {
                        val died = listOf("you died · hit it again" to Theme.HUD_HINT)
                        toast(b, if (share.isEmpty()) died else died + (" · " to Theme.HUD_HINT) + share, bar)
                    }
                }
                continue
            }
            if (b.id !in hit) continue
            if (b.id !in joined && (b.id == mania?.id || Assist.aggroed(b))) join(b.id, dist ?: Float.MAX_VALUE)
            val on = body != null && !body.isDeadOrDying && "MANIA" !in b.mechanics && aimed(body, me)
            if (on) lastOn[b.id] = now
            val n = if (on) (facing[b.id] ?: 0) + 1 else 0
            facing[b.id] = n
            if (n >= HOLD) heldAt[b.id] = now
            val held = now - (heldAt[b.id] ?: 0L) < LINGER_MS
            val aggro = cfg.aggroWarn && (held || b.id in joined)
            val line = buildList {
                if (aggro) add("Aggroed" to Theme.DANGER)
                if (aggro && share.isNotEmpty()) add(" · " to Theme.HUD_HINT)
                addAll(share)
            }
            if (cfg.aggroAlert) toast(b, line, bar, if (aggro) Theme.DANGER else Theme.HUD_ACCENT)
            if (n >= HOLD && cfg.aggroAdopt && b.id != adopted && now - (lastOn[adopted] ?: 0L) > SWITCH_MS) {
                adopted = b.id
                farSince = 0L
            }
        }
        val ids = BossTracker.owners().keys
        facing.keys.retainAll(ids)
        joined.retainAll(ids)
        lastOn.keys.retainAll(ids)
        heldAt.keys.retainAll(ids)
        forgot.keys.retainAll(ids)
        if (!cfg.aggroAdopt || adopted !in ids) adopted = -1
        leave(lvl.getEntity(adopted)?.distanceTo(me), now)
    }

    private fun toast(b: BossTracker.Boss, line: List<Pair<String, Int>>, bar: Float? = null, edge: Int = Theme.HUD_ACCENT) {
        if (line.isNotEmpty()) Toasts.hold("aggro${b.id}", "${b.owner}'s boss", line, bar, edge)
    }

    // a mechanic hit you, so you're in the fight
    private fun join() {
        val mc = Minecraft.getInstance()
        val lvl = mc.level ?: return
        val me = mc.player ?: return
        if (BossTracker.bosses.any { it.owner == me.name.string }) return // could be our own boss
        val (b, dist) = BossTracker.bosses.filter { it.id in hit }
            .map { b -> b to (lvl.getEntity(b.id)?.let { BossTracker.bodyUnder(lvl, it) }?.distanceTo(me) ?: Float.MAX_VALUE) }
            .minByOrNull { it.second } ?: return
        join(b.id, dist)
    }

    private fun join(id: Int, dist: Float) {
        joined += id
        if (ConfManager.config.bosses.aggroAdopt && adopted == -1 && dist <= LEAVE) {
            adopted = id
            lastOn[id] = System.currentTimeMillis()
            farSince = 0L
        }
    }

    private fun leave(dist: Float?, now: Long) {
        if (dist == null || dist <= LEAVE) {
            farSince = 0L
            return
        }
        if (farSince == 0L) farSince = now
        if (now - farSince > LEAVE_MS) adopted = -1
    }

    private fun clear() {
        facing.clear()
        hit.clear()
        forgot.clear()
        joined.clear()
        lastOn.clear()
        heldAt.clear()
        Assist.clear()
        adopted = -1
    }

    // close enough to hit, and nobody else near the boss is closer to where it's looking
    private fun aimed(body: LivingEntity, me: Player): Boolean {
        if (body.distanceTo(me) > RANGE) return false
        val off = aim(body, me)
        if (off > ANGLE) return false
        return me.level().players().none {
            it !== me && it !== body && it.gameProfile.name().trim() != "Bloodfiend" &&
                    it.distanceTo(body) <= CROWD && aim(body, it) <= off + MARGIN
        }
    }

    // how far boss's head is turned
    private fun aim(body: LivingEntity, p: Player): Float {
        val want = Math.toDegrees(atan2(-(p.x - body.x), p.z - body.z)).toFloat()
        return Mth.degreesDifferenceAbs(want, body.yHeadRot)
    }
}