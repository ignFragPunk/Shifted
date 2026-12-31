package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.config.Quest
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Chat
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.network.chat.Component
import net.minecraft.world.scores.PlayerTeam
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.round
import kotlin.math.roundToInt

// accurate quest xp calculator
object QuestXp {

    // hypixel text \\
    private val GAIN = Regex("""\+([\d,.]+) Combat(?: \(([\d,.]+)/)?""")
    private val SLAY = Regex("""^\s*» Slay ([\d,]+) Combat XP worth of Vampires""", RegexOption.MULTILINE)
    private val OVER = Regex("""^\s*(SLAYER QUEST (STARTED|COMPLETE|FAILED)!|SLAYER BOSS! The .+ spawned!|Your Slayer Quest has been cancelled!)""", RegexOption.MULTILINE)
    private val BOARD = Regex("""([\d,]+)/([\d,]+)\)? (Kills|Combat XP)""")

    // combat xp without bonus \\
    private val SHARED = listOf(5.0, 7.5) // loot shared boss, without and with steak
    private val KILLS = listOf(30.0, 40.0, 45.0, 60.0) // thrall, fledgling, both with steak
    private const val FLAT = 5.0 // some accounts get 5 more combat xp per kill, idk from what
    private val NEXT = listOf(
        "next kill spawns boss" to Theme.DANGER,
        "fledgling or steak spawns boss" to Theme.GOLD,
        "next steak spawns boss" to Theme.HUD_TEXT,
        "steaked fledgling spawns boss" to Theme.HUD_TEXT,
    )

    // hypixel shows the same +N 3 times per kill, so we only count it once \\
    private const val REPEAT_MS = 800L // time between them
    private const val SHOWN_MS = 1250L // all 3 of them
    private const val WAIT_MS = 3000L

    private var ticks = 0
    private var board = ""
    private var mine = "-" // our line in the scoreboard
    private var last: String? = null
    private var all = 0.0 // all combat xp
    private var lastAt = 0L
    private var killAt = 0L
    private var real: IntRange? = null // what hypixel's kills line can mean in xp, omg real
    private var realAt = 0L
    private val acc get() = ConfManager.account
    private val quest get() = acc.quest

    fun register() {
        Chat.onMessage(::chat)
        ClientReceiveMessageEvents.GAME.register { msg, overlay -> if (overlay && Location.inRift()) bar(msg.string.replace(Sidebar.COLOR, "")) }
        ClientTickEvents.END_CLIENT_TICK.register { if (++ticks % 20 == 0) if (Location.onHypixel() && Location.inRift()) line() else all = 0.0 }
    }

    fun total() = quest.exact + quest.gains.sumOf { xp(it) }

    // which kill spawns the boss
    fun next(): Pair<String, Int>? {
        if (quest.target == 0) return null
        val left = quest.target - total()
        return NEXT.getOrNull(KILLS.indexOfFirst { left <= ((it * acc.combat + acc.flat) / acc.combat).roundToInt() })
    }

    private fun chat(text: String) {
        if (OVER.containsMatchIn(text)) {
            acc.quest = Quest()
            real = null
        }
        SLAY.find(text)?.let { quest.target = number(it.groupValues[1]) }
    }

    private fun bar(text: String) {
        val now = System.currentTimeMillis()
        val m = GAIN.find(text)
        val same = m?.value == last && now - lastAt < REPEAT_MS
        last = m?.value
        lastAt = now
        if (m == null || same && now - killAt <= SHOWN_MS) return
        killAt = now
        val (n, sum) = m.groupValues.drop(1).map { it.replace(",", "").toDoubleOrNull() ?: 0.0 }
        val old = all
        all = sum
        if (quest.target == 0 || sum > 0 && sum == old) return
        quest.gains += n
        solve()
        if (n >= KILLS[0] && xp(n) == 0) {
            quest.exact = total()
            quest.gains.removeAll { xp(it) > 0 }
            quest.goals.clear()
            solve()
        }
        val rest = sum - old - n
        if (old > 0 && rest > KILLS[0] * acc.combat + acc.flat - 1) quest.exact += (rest / acc.combat).roundToInt()
        ConfManager.saveAccount()
        line()
    }

    // replaces hypixel's kills line with the real xp
    fun line() {
        board()
        check()
        val cfg = ConfManager.config.slayers
        if (!cfg.questXp || !cfg.questBoard || quest.target == 0 || !Location.inRift()) return
        val team = Sidebar.teams().firstOrNull { plain(it).let { text -> text == mine || BOARD.containsMatchIn(text) } } ?: return
        val (text, color) = next()?.let { it.first.removeSuffix(" spawns boss") to it.second } ?: ("Combat XP" to 0xAAAAAA)
        team.setPlayerPrefix(Component.literal(" §7(§e${total()}§7/§c${quest.target}§7) ")) // same look as hypixel
        team.setPlayerSuffix(Component.literal(text).withColor(color and 0xFFFFFF))
        mine = plain(team)
        BOARD.find(mine)?.let { board = it.value } // so we don't read our own line
    }

    private fun plain(team: PlayerTeam?) = Sidebar.text(team).replace(Sidebar.COLOR, "")

    // 17/30 Kills = xp / one kill, 888/900 combat xp = the real xp, it appears after 3 min if afk
    private fun board() {
        val m = Sidebar.lines().firstNotNullOfOrNull { BOARD.find(it) } ?: return
        if (m.value == board) return
        board = m.value
        val (x, y, what) = m.destructured
        real = null
        if (what == "Kills") {
            if (quest.target == 0) return
            real = number(x) * quest.target / number(y)..(number(x) + 1) * quest.target / (number(y) - 1).coerceAtLeast(1)
            realAt = System.currentTimeMillis()
            if (quest.goals.add(number(y))) solve()
        } else {
            quest.target = number(y)
            quest.exact = number(x)
            quest.gains.clear()
        }
    }

    // if you did a quest without the mod, the old xp is still saved
    private fun check() {
        val range = real ?: return
        val one = (KILLS.last() + FLAT).toInt()
        if (System.currentTimeMillis() - maxOf(killAt, realAt) < WAIT_MS || total() in range.first - one..range.last + one) return
        val gains = total() - quest.exact
        quest.exact = gains.coerceIn(range) - gains
        ConfManager.saveAccount()
    }

    // finds your bonus
    private fun solve() {
        val seen = quest.gains.filter { it >= KILLS[0] }.distinct()
        val old = acc.combat to acc.flat
        val fits = seen.flatMap { n -> KILLS.flatMap { listOf(n / it to 0.0, (n - FLAT) / it to FLAT) } }
            .filter { (c, _) -> c in 1.0..2.5 && abs(c * 100 - round(c * 100)) < 0.05 }
            .map { (c, flat) -> round(c * 100) / 100 to flat }
        val (c, flat) = (fits + old).maxWith(compareBy({ score(seen, it) }, { it == old }, { -it.first }))
        acc.combat = c
        acc.flat = flat
    }

    private fun score(seen: List<Double>, bonus: Pair<Double, Double>): Int {
        val xp = seen.map { xp(it, bonus.first, bonus.second) }.filter { it > 0 }
        return xp.size + quest.goals.count { y -> xp.any { ceil(quest.target / it.toDouble()).toInt() == y } }
    }

    private fun xp(n: Double, combat: Double = acc.combat, flat: Double = acc.flat) =
        if ((SHARED + KILLS).any { abs(it * combat + flat - n) < 0.06 }) (n / combat).roundToInt() else 0

    private fun number(s: String) = s.replace(",", "").toInt()
}