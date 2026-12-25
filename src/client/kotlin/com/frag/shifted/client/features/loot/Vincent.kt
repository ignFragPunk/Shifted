package com.frag.shifted.client.features.loot

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.world.item.ItemStack

// vincent menu
object Vincent {
    private val BOOST = Regex("""(\d)x as common during SkyBlock Year\s+(\d+)""")
    private const val YEAR_ZERO = 1_559_829_300L // skyblock calendar start
    private const val YEAR = 446_400L // seconds

    private val account get() = ConfManager.account

    fun register() = ClientTickEvents.END_CLIENT_TICK.register { client ->
        val screen = client.gui.screen() as? AbstractContainerScreen<*> ?: return@register
        if ("Dyes" in screen.title.string && Location.onHypixel()) read(screen.menu.slots.map { it.item })
    }

    // the dyes menu
    private fun read(items: List<ItemStack>) {
        val boosts = items.mapNotNull { i -> BOOST.find(lore(i))?.let { i.hoverName.string to it.groupValues } }
        if (boosts.size < 3) return // still loading
        account.dyeYear = boosts[0].second[2].toLong()
        account.sangria = boosts.find { "Sangria" in it.first }?.second?.get(1)?.toInt() ?: 1
    }

    private fun lore(item: ItemStack) = item.get(DataComponents.LORE)?.lines()?.joinToString(" ") { it.string.replace(Sidebar.COLOR, "") } ?: ""

    // 1x until you open the menu that year
    fun sangria() = if (account.dyeYear == (System.currentTimeMillis() / 1000 - YEAR_ZERO) / YEAR) account.sangria else 1
}