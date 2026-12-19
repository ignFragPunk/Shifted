package com.frag.shifted.client.commands

import com.frag.shifted.client.gui.HudEditScreen
import com.frag.shifted.client.gui.ShiftedScreen
import com.mojang.brigadier.CommandDispatcher
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft

// /shifted opens the menu and /shifted hud opens the hud editor
object ShiftedCommand {
    private var openMenu = false
    private var openHud = false

    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ -> registerCommand(dispatcher) }
        ClientTickEvents.END_CLIENT_TICK.register(::onTick)
    }

    private fun registerCommand(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        dispatcher.register(
            ClientCommands.literal("shifted")
                .executes { _ ->
                    openMenu = true
                    1
                }
                .then(
                    ClientCommands.literal("hud").executes { _ ->
                        openHud = true
                        1
                    }
                )
        )
    }

    private fun onTick(client: Minecraft) {
        if (!openMenu && !openHud) return
        if (client.gui.screen() != null) return
        client.gui.setScreen(if (openHud) HudEditScreen(null) else ShiftedScreen())
        openMenu = false
        openHud = false
    }
}