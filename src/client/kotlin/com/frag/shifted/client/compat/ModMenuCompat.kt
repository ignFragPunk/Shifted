package com.frag.shifted.client.compat

import com.frag.shifted.client.gui.ShiftedScreen
import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi

// the configure button in mod menu
object ModMenuCompat : ModMenuApi {
    override fun getModConfigScreenFactory(): ConfigScreenFactory<*> =
        ConfigScreenFactory { parent -> ShiftedScreen(parent) }
}