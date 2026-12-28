package com.frag.shifted.client.features.vampire

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Time
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent

// how long each part of your boss took
object FightResults {
    private const val FAILED_MS = 15_000L // longer = stonewrath happened
    private val MANIAS = mapOf("I" to 1, "II" to 1, "III" to 2, "IV" to 2, "V" to 3)
    private val LABELS = listOf("First phase", "First skip", "Second skip", "Third skip")

    private val times = ArrayList<Long>() // mania start, mania end, ...

    fun register() = ClientTickEvents.END_CLIENT_TICK.register { tick() }

    fun start() = times.clear()

    private fun tick() {
        val boss = BossTracker.own ?: return
        val on = times.size % 2 == 1
        if (("MANIA" in boss.mechanics) != on) times += System.currentTimeMillis()
    }

    // goes after the kill time
    fun link(boss: String, spawn: Long, end: Long): Component? {
        if (times.size != 2 * (MANIAS[BossRate.tier] ?: return null)) return null // missed one
        val all = (listOf(spawn) + times + end).zipWithNext { a, b -> b - a } // every second one is a mania
        val parts = all.filterIndexed { i, _ -> i % 2 == 0 }
        val best = ConfManager.account.parts[boss].orEmpty()
        ConfManager.account.parts[boss] = parts.mapIndexed { i, ms -> minOf(ms, best.getOrNull(i) ?: ms) }
        val box = Component.literal("Fight results").withColor(Theme.HUD_ACCENT_RGB)
        parts.forEachIndexed { i, ms ->
            if (i > 0) box.append(Component.literal("\nMania $i ${Time.exact(all[2 * i - 1])}").withColor(Theme.HUD_HINT_RGB))
            box.append(Component.literal("\n${LABELS[i]} ").withColor(Theme.HUD_HINT_RGB))
            box.append(Component.literal(Time.exact(ms)).withColor(Theme.HUD_TEXT_RGB))
            val old = best.getOrNull(i)
            val (note, color) = when {
                failed(i, ms) -> " failed" to Theme.DANGER
                old == null -> return@forEachIndexed
                ms <= old -> " best" to Theme.READY_RGB
                else -> " +${Time.exact(ms - old)}" to Theme.DANGER
            }
            box.append(Component.literal(note).withColor(color))
        }
        box.append(Component.literal("\nclick to share").withColor(Theme.HUD_HINT_RGB))
        val share = parts.indices.joinToString(", ") { "${LABELS[it]} ${Time.exact(parts[it])}${if (failed(it, parts[it])) " failed" else ""}" }
        return Component.literal(" (hover for results)").withStyle { s ->
            s.withColor(Theme.HUD_ACCENT_RGB)
                .withClickEvent(ClickEvent.SuggestCommand("/pc $share"))
                .withHoverEvent(HoverEvent.ShowText(box))
        }
    }

    // t1 has no stonewrath
    private fun failed(i: Int, ms: Long) = i > 0 && ms > FAILED_MS && BossRate.tier != "I"
}