package com.frag.shifted.client.features.slayers

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.config.SlayerSession
import com.frag.shifted.client.features.loot.DropOdds
import com.frag.shifted.client.features.vampire.BossTracker
import com.frag.shifted.client.features.vampire.Broadcast
import com.frag.shifted.client.features.vampire.FightResults
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.hud.Toasts
import com.frag.shifted.client.utils.Chat
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import com.frag.shifted.client.utils.Time
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component

// slayer kills, kill times and quest info
object BossRate {

    // chat text \\
    private val STARTED = Regex("""^\s*SLAYER QUEST STARTED!""", RegexOption.MULTILINE)
    private val SPAWNED = Regex("""^\s*SLAYER BOSS! The .+ spawned!""", RegexOption.MULTILINE)
    private val COMPLETE = Regex("""^\s*SLAYER QUEST COMPLETE!""", RegexOption.MULTILINE)
    private val LEVEL = Regex("""^\s*(\w+) Slayer LVL \d+""", RegexOption.MULTILINE)
    private val CANCELLED = Regex("""^\s*(Your Slayer Quest has been cancelled!|SLAYER QUEST FAILED!)""", RegexOption.MULTILINE)
    private val ROMAN = Regex("^[IVX]+$")
    private val AREA = Regex("""^\S (.+)$""")
    private val REBOOT = Regex("""^\s*\[Important] This server will restart soon""", RegexOption.MULTILINE)

    // timings \\
    private const val OFFLINE_MS = 5 * 3_600_000L // offline this long = start over
    private const val AFK_MS = 8 * 3_600_000L // no kill this long = that session resets
    private const val SAVE_MS = 60_000L
    private const val SHOW_MS = 10_000L
    private const val DEAD_MS = 3_000L // quest complete comes 1.5s after 0 hp
    private const val BREAK = 3 // a boss taking 3x longer than normal = break
    private const val MIN_CYCLE_MS = 60_000L // a boss is 1 min at least, so short waits aren't breaks

    var lastType: Slayer? = null
        private set
    var tier: String? = null
        private set
    var lastKillAt = 0L
        private set
    var bossAlive = false
        private set
    var questActive = false
        private set
    val startSeen get() = questStart > 0L

    private val sessions get() = ConfManager.account.slayerSessions
    private var areas = listOf<String>()
    private var ticks = 0
    private var lastSave = 0L
    private var pending = false
    private var questStart = 0L
    private var spawnAt = 0L
    private var deadAt = 0L // last death, inferno's demons die first
    private var rebooted = false
    private var away = false

    fun register() {
        Chat.onMessage(::chat)
        ClientTickEvents.END_CLIENT_TICK.register {
            if (++ticks % 20 != 0 || !Location.onHypixel()) return@register
            clock()
            quest()
        }
    }

    fun reset() {
        sessions.clear()
        ConfManager.saveAccount()
        lastType = null
        pending = false
        tier = null
        lastKillAt = 0L
    }

    // counting \\
    private fun chat(text: String) {
        if (REBOOT.containsMatchIn(text) && atBossSpot()) rebooted = true
        if (STARTED.containsMatchIn(text)) {
            questStart = System.currentTimeMillis()
            spawnAt = 0L
        }
        if (SPAWNED.containsMatchIn(text)) {
            spawnAt = System.currentTimeMillis()
            FightResults.start()
        }
        if (CANCELLED.containsMatchIn(text)) {
            questStart = 0L
            spawnAt = 0L
            pending = false
        }
        if (COMPLETE.containsMatchIn(text)) pending = true
        val level = LEVEL.find(text)
        if (pending && level != null) {
            pending = false
            val type = Slayer.fromChat(level.groupValues[1]) ?: return
            kill(type)
        }
    }

    // death packet
    fun died(id: Int) {
        if (spawnAt > 0L && BossTracker.isBody(id)) deadAt = System.currentTimeMillis()
    }

    private fun kill(type: Slayer) {
        val now = System.currentTimeMillis()
        val s = sessions.getOrPut(key(type)) {
            SlayerSession().apply {
                if (questStart > 0L) {
                    activeMs = now - questStart
                    startKnown = true
                }
            }
        }
        if (s.kills > 0 || s.startKnown) cut(s, s.activeMs - s.killMs)
        s.kills++
        s.killMs = s.activeMs
        s.lastKill = now
        DropOdds.kill(type, now)
        lastType = type
        lastKillAt = now
        if (spawnAt > 0L) time(key(type), (if (now - deadAt < DEAD_MS) deadAt else now) - spawnAt)
        spawnAt = 0L
        ConfManager.saveAccount()
    }

    // spawn to 0 hp, or to quest complete if that wasn't seen
    private fun time(boss: String, ms: Long) {
        val best = ConfManager.account.best[boss]
        val new = best == null || ms < best
        if (new) ConfManager.account.best[boss] = ms
        val took = Time.exact(ms)
        val old = if (new) "" else " · best ${Time.exact(best)}"
        val pb = if (new) "PERSONAL BEST! " else ""
        if (ConfManager.config.slayers.killTime) {
            val title = listOfNotNull(lastType?.display, tier, "killed").joinToString(" ")
            Toasts.show(title, took + old.ifEmpty { " · personal best" }, shine = Theme.GOLD_RGB.takeIf { new })
            val line = Component.literal("$pb$title in $took$old").withColor(if (new) Theme.GOLD_RGB else Theme.HUD_TEXT_RGB)
            FightResults.link(boss, spawnAt, spawnAt + ms)?.let { line.append(it) }
            Minecraft.getInstance().schedule { Chat.send(line) } // below hypixel's message
        }
        if (lastType == Slayer.VAMPIRE) Broadcast.killed(took, pb)
    }

    // break ? take it out of the boss time
    private fun cut(s: SlayerSession, cycle: Long) {
        val usual = usual(s)
        if (usual != null && cycle > BREAK * usual) s.activeMs -= cycle - usual
        s.cycles += cycle
        if (s.cycles.size > 20) s.cycles.removeAt(0)
    }

    private fun usual(s: SlayerSession) = s.cycles.sorted().getOrNull(s.cycles.size / 2)?.coerceAtLeast(MIN_CYCLE_MS)

    private fun clock() {
        val acc = ConfManager.account
        val now = System.currentTimeMillis()
        if (acc.lastOnline > 0L && now - acc.lastOnline > OFFLINE_MS) sessions.clear()
        sessions.values.removeIf { now - it.lastKill > AFK_MS }
        val dt = if (acc.lastOnline > 0L) (now - acc.lastOnline).coerceIn(0L, 5_000L) else 0L
        if (rebooted && !atBossSpot()) away = true
        else if (away) {
            rebooted = false
            away = false
        }
        lastType?.let { session(it) }?.let { if (!away && atBossSpot()) it.activeMs += dt } // only time spent where that boss spawns
        acc.lastOnline = now
        if (now - lastSave > SAVE_MS) {
            lastSave = now
            ConfManager.saveAccount()
        }
    }

    private fun quest() {
        val lines = Sidebar.lines()
        areas = lines.mapNotNull { AREA.matchEntire(it)?.groupValues?.get(1) }
        val start = lines.indexOf("Slayer Quest")
        questActive = start != -1
        bossAlive = start != -1 && "Slay the boss!" in lines.drop(start + 1)
        if (start == -1) return
        for (line in lines.drop(start + 1)) {
            val type = Slayer.fromBoard(line) ?: continue
            lastType = type
            tier = line.substringAfterLast(' ').takeIf { ROMAN.matches(it) }
            return
        }
    }

    private fun atBossSpot() = lastType?.areas?.any { it in areas } == true

    private fun key(type: Slayer) = type.name + (tier?.let { "_$it" } ?: "")

    fun session(type: Slayer) = sessions[key(type)]

    fun showHud(): Boolean {
        if (lastType == null) return false
        return atBossSpot() || bossAlive || System.currentTimeMillis() - lastKillAt < SHOW_MS
    }

    fun liveMs(s: SlayerSession): Long {
        val gap = System.currentTimeMillis() - ConfManager.account.lastOnline
        return s.activeMs + if (Location.onHypixel()) gap.coerceIn(0L, 5_000L) else 0L
    }

    // break ? then don't count time
    fun paused(s: SlayerSession) = usual(s)?.let { liveMs(s) - s.killMs > BREAK * it } ?: false

    // bosses per hour
    fun rate(s: SlayerSession): Double? {
        val n = if (s.startKnown) s.kills else s.kills - 1
        if (n < 1 || s.killMs <= 0L) return null
        val since = liveMs(s) - s.killMs
        val grace = 2 * s.killMs / n
        val ms = if (since <= grace || paused(s)) s.killMs else s.killMs + since - grace
        return n * 3_600_000.0 / ms
    }
}
