package com.frag.shifted.client

import com.frag.shifted.client.commands.ShiftedCommand
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.slayers.BossAlert
import com.frag.shifted.client.features.slayers.BossRate
import com.frag.shifted.client.features.vampire.BossHitbox
import com.frag.shifted.client.features.vampire.BossTracker
import com.frag.shifted.client.features.vampire.Broadcast
import com.frag.shifted.client.features.vampire.FightResults
import com.frag.shifted.client.features.rift.CruxHelper
import com.frag.shifted.client.features.rift.Effigies
import com.frag.shifted.client.features.rift.TpBox
import com.frag.shifted.client.features.rift.ScribeSkip
import com.frag.shifted.client.features.loot.DropData
import com.frag.shifted.client.features.loot.DropOdds
import com.frag.shifted.client.features.loot.DropSource
import com.frag.shifted.client.features.loot.LootShare
import com.frag.shifted.client.features.loot.Vincent
import com.frag.shifted.client.features.vampire.Hounds
import com.frag.shifted.client.features.visual.ItemRenamer
import com.frag.shifted.client.features.vampire.LandingBox
import com.frag.shifted.client.features.vampire.ManiaHelper
import com.frag.shifted.client.features.vampire.ManiaWarning
import com.frag.shifted.client.features.vampire.PhaseSkip
import com.frag.shifted.client.features.vampire.QuestXp
import com.frag.shifted.client.features.vampire.StakeAlert
import com.frag.shifted.client.features.visual.NauseaRemover
import com.frag.shifted.client.features.visual.PartyHighlight
import com.frag.shifted.client.features.visual.Perf
import com.frag.shifted.client.features.visual.StashLine
import com.frag.shifted.client.features.vampire.Tracers
import com.frag.shifted.client.features.rift.UbikReminder
import com.frag.shifted.client.features.slayers.Sven
import com.frag.shifted.client.features.vampire.Aggro
import com.frag.shifted.client.hud.HudManager
import com.frag.shifted.client.utils.DepthGlow
import com.frag.shifted.client.utils.Location
import com.frag.shifted.client.utils.UpdateChecker
import net.fabricmc.api.ClientModInitializer

object ShiftedClient : ClientModInitializer {
	override fun onInitializeClient() {
		ConfManager.load()
		ConfManager.loadAccount()
		ShiftedCommand.register()
		UbikReminder.register()
		HudManager.register()
		NauseaRemover.register()
		PartyHighlight.register()
		Perf.register()
		StashLine.register()
		BossRate.register()
		Location.register()
		ItemRenamer.register()
		DropSource.register()
		LootShare.register()
		DropOdds.register()
		Vincent.register()
		DropData.load()
		BossTracker.register()
		ManiaWarning.register()
		BossAlert.register()
		Hounds.register()
		LandingBox.register()
		BossHitbox.register()
		Tracers.register()
		DepthGlow.register()
		ManiaHelper.register()
		PhaseSkip.register()
		StakeAlert.register()
		Aggro.register()
		Broadcast.register()
		FightResults.register()
		CruxHelper.register()
		ScribeSkip.register()
		TpBox.register()
		Effigies.register()
		QuestXp.register()
		Sven.register()
		UpdateChecker.register()
	}
}
