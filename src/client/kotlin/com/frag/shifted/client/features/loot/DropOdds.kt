package com.frag.shifted.client.features.loot

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.config.DryStreak
import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.features.slayers.Slayer
import com.frag.shifted.client.utils.Chat
import net.minecraft.client.Minecraft

// how dry you are on each drop, rng meter not counted
object DropOdds {
    private const val BURGER = "MCGRUBBER_BURGER" // 0 in 400 bosses since the loot rework
    private const val DROP_MS = 4_000L // drops come right before quest complete
    private val DYE = Regex("""^WOW! (?:\[\S+] )?(\w+) found an? (.+ Dye)""", RegexOption.MULTILINE)

    private val account get() = ConfManager.account
    private val got = HashMap<String, Long>() // drops from this boss

    val mf get() = account.mf[Slayer.VAMPIRE.name]

    val all get() = of("V")

    // what your current or last boss drops
    fun drops() = if (BossRate.lastType == Slayer.VAMPIRE) of(BossRate.tier) else emptyList()

    private fun of(tier: String?) = DropData.of("Bloodfiend $tier").filter { it.id != BURGER }

    private fun next(d: DropData.Drop) = (d.chance / 100 * (1 + (mf ?: 0.0) / 100) * if (d.id == "DYE_SANGRIA") Vincent.sangria() else 1).coerceAtMost(1.0)

    fun drop(items: List<DropData.Item>, v: Double) {
        BossRate.lastType?.let { if (v > 0) account.mf[it.name] = v }
        for (d in drops()) if (d.item in items) got[d.id] = System.currentTimeMillis()
    }

    fun register() = Chat.onMessage(::dye)

    // dyes have their own line, loot share ones start with SUPER WOW
    private fun dye(text: String) {
        val (player, dye) = DYE.find(text)?.destructured ?: return
        if (player != Minecraft.getInstance().player?.name?.string) return
        for (d in drops()) if (d.name == dye) {
            got[d.id] = System.currentTimeMillis()
            account.dry.remove(d.id) // in case the kill came first
        }
    }

    fun kill(type: Slayer, now: Long) {
        if (type == Slayer.VAMPIRE) for (d in drops()) {
            if (now - (got[d.id] ?: 0L) < DROP_MS) account.dry.remove(d.id)
            else account.dry.getOrPut(d.id) { DryStreak() }.apply {
                kills++
                dry += next(d)
            }
        }
        got.clear()
    }
}