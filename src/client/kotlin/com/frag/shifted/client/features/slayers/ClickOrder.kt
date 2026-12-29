package com.frag.shifted.client.features.slayers

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.Impel
import com.frag.shifted.client.utils.Location
import com.frag.shifted.mixin.KeyMappingAccessor
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.world.phys.EntityHitResult

// mc runs presses in its own order, so a click can use the wrong slot
// your order would get changed ? that press and everything after it waits 1 tick
object ClickOrder {
    private val queue = ArrayDeque<KeyMapping>() // your presses in order
    private val held = HashMap<KeyMapping, Int>() // presses waiting for next tick
    private var late = 0 // impel clicks from last tick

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
    fun press(key: InputConstants.Key) {
        if (clicks(opts().keyAttack) == 0) late = 0 // menus wipe waiting clicks
        if (on()) for (k in tracked()) if (k.matches(key)) queue.addLast(k)
    }

    // start of tick: sync with mc, then find the first press that's out of order
    fun startTick() {
        held.clear()
        // aiming at a mob? skip it, else it hits while hypixel still has old angle
        if (Minecraft.getInstance().hitResult is EntityHitResult) repeat(late) { opts().keyAttack.consumeClick() }
        late = 0
        val turned = Impel.waits()
        if (!on() && !turned) return queue.clear()
        sync()
        val using = Minecraft.getInstance().player?.isUsingItem == true
        var top = 0
        var cut = false
        for (k in queue) {
            if (!cut && (rank(k) < top || turned && k === opts().keyAttack)) cut = true
            if (!cut) top = rank(k)
            else if (!using || rank(k) < 9) held.merge(k, 1, Int::plus)
        }
        if (turned) late = held[opts().keyAttack] ?: 0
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