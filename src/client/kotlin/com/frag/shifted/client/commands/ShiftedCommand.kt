package com.frag.shifted.client.commands

import com.frag.shifted.client.gui.ShiftedScreen
import com.mojang.brigadier.CommandDispatcher
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft

// /shifted opens the menu once the chat screen has closed
object ShiftedCommand {
    private var openNext = false

    fun register() {
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ -> registerCommand(dispatcher) }
        ClientTickEvents.END_CLIENT_TICK.register(::onTick)
    }

    private fun registerCommand(dispatcher: CommandDispatcher<FabricClientCommandSource>) {
        dispatcher.register(
            ClientCommands.literal("shifted")
                .executes { _ ->
                    openNext = true
                    1
                }
        )
    }

    private fun onTick(client: Minecraft) {
        if (!openNext) return
        if (client.gui.screen() != null) return
        openNext = false
        client.gui.setScreen(ShiftedScreen())
    }
}
