package com.frag.shifted.client.compat

import com.frag.shifted.client.gui.ShiftedScreen
import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi

// mod menu "Configure" button
object ModMenuCompat : ModMenuApi {
    override fun getModConfigScreenFactory(): ConfigScreenFactory<*> =
        ConfigScreenFactory { parent -> ShiftedScreen(parent) }
}