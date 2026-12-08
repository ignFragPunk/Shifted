package com.frag.shifted.client.features.slayers

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Location
import com.frag.shifted.mixin.KeyMappingAccessor
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft

// mc runs a tick's presses in its own order, not yours, so a click can go out with the wrong slot (MC-28289)
// your order would get changed ? that press and everything after it waits 1 tick
object ClickOrder {
    private val queue = ArrayDeque<KeyMapping>() // your presses in order
    private val held = HashMap<KeyMapping, Int>() // presses waiting for next tick

    private fun on() = ConfManager.config.slayers.clickOrder && Location.onHypixel()
    private fun opts() = Minecraft.getInstance().options
    private fun tracked() = opts().keyHotbarSlots.toList() + opts().keyAttack + opts().keyUse
    private fun clicks(k: KeyMapping) = (k as KeyMappingAccessor).`shifted$clicks`()

    // mc runs presses low to high: hotbar 1-9 = 0-8, left click = 9, right click = 10
    // lower than the one before ? it waits a tick
    private fun rank(k: KeyMapping) = when (k) {
        opts().keyAttack -> 9
        opts().keyUse -> 10
        else -> opts().keyHotbarSlots.indexOf(k)
    }

    // every key and mouse press comes through here
    fun onPress(key: InputConstants.Key) {
        if (on()) for (k in tracked()) if (k.matches(key)) queue.addLast(k)
    }

    // start of tick: sync with mc, then find the first press that's out of order
    fun startTick() {
        held.clear()
        if (!on()) return queue.clear()
        sync()
        val using = Minecraft.getInstance().player?.isUsingItem == true
        var top = 0
        var cut = false
        for (k in queue) {
            if (!cut && rank(k) < top) cut = true
            if (!cut) top = rank(k)
            else if (!using || rank(k) < 9) held.merge(k, 1, Int::plus)
        }
    }

    // true = this press waits for next tick
    fun hold(key: KeyMapping): Boolean {
        val wait = held[key] ?: return false
        return clicks(key) <= wait // only the waiting ones left
    }

    // right click waiting ? mc's hold-to-repeat waits too, else it fires with the old item
    fun holdsUse() = held.containsKey(opts().keyUse)

    // same as before with left click, else it hits with the old item
    fun holdsAttack() = held.containsKey(opts().keyAttack)

    // mc wipes presses sometimes (menus etc), so match its counters
    // used = oldest, unseen = old
    private fun sync() {
        for (k in tracked().asReversed()) {
            val have = queue.count { it === k }
            val real = clicks(k)
            repeat(have - real) { queue.remove(k) }
            repeat(real - have) { queue.addFirst(k) }
        }
    }
}