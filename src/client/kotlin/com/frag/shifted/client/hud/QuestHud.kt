package com.frag.shifted.client.hud

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.QuestXp
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.utils.Location

object QuestHud : TextHud {
    private val cfg get() = ConfManager.config.slayers
    private val target get() = ConfManager.account.quest.target

    override val name = "Quest XP"
    override var posX: Float
        get() = cfg.questX
        set(v) { cfg.questX = v }
    override var posY: Float
        get() = cfg.questY
        set(v) { cfg.questY = v }
    override var scale: Float
        get() = cfg.questScale
        set(v) { cfg.questScale = v }

    override fun enabled() = cfg.questXp && !cfg.questBoard && target > 0 && Location.onHypixel() && Location.inRift()

    override fun lines() = listOfNotNull(
        listOf("Quest XP " to Theme.HUD_HINT, "${QuestXp.total()}/$target" to Theme.HUD_TEXT),
        QuestXp.next()?.let { listOf(it) },
    )
}