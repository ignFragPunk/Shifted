package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.Bloodfiend
import com.frag.shifted.client.features.vampire.PhaseSkip
import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.gui.pages.Rows.ROW
import com.frag.shifted.client.gui.pages.Rows.subSubAnim
import com.frag.shifted.client.gui.pages.Rows.sub
import com.frag.shifted.client.gui.widgets.ColorPicker
import com.frag.shifted.client.gui.widgets.Segmented
import com.frag.shifted.client.gui.widgets.Stepper
import com.frag.shifted.client.gui.widgets.TextField
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent

class VampirePage : Page {
    private val bosses get() = ConfManager.config.bosses
    private val bc get() = ConfManager.config.broadcast
    private val skip get() = ConfManager.config.skip
    private val slayers get() = ConfManager.config.slayers

    // mechanics hud \\
    private val hudTitle = "Mechanics Hud"
    private val hud = Segmented.toggle(bosses.hud) { bosses.hud = it }
    private var exp = if (bosses.hud) 1f else 0f

    // one on/off and color per mechanic
    private class Row(val m: Bloodfiend.Mechanic, val toggle: Segmented, val color: ColorPicker)
    private val rows = Bloodfiend.MECHANICS.map { m ->
        Row(m,
            Segmented.toggle(m.key !in bosses.hidden, 70) {
                if (it) bosses.hidden.remove(m.key) else bosses.hidden.add(m.key)
            },
            ColorPicker(bosses.colors[m.key], m.color) { c ->
                if (c == null) bosses.colors.remove(m.key) else bosses.colors[m.key] = c
            })
    }

    private val maniaTitle = "Mania ending warning"
    private val maniaWarn = Segmented.toggle(bosses.maniaLastRing) { bosses.maniaLastRing = it }

    private val ichorTitle = "predictor"
    private val ichorPre = Segmented(listOf("Off", "5s", "10s"), when (bosses.ichorPredict) { 5 -> 1; 10 -> 2; else -> 0 }) {
        bosses.ichorPredict = when (it) { 1 -> 5; 2 -> 10; else -> 0 }
    }.apply { w = 100 }

    private val boxTitle = "landing box"
    private val clotBox = Segmented.toggle(bosses.clotBox) { bosses.clotBox = it }
    private val springBox = Segmented.toggle(bosses.springBox) { bosses.springBox = it }

    private val tracerTitle = "tracer"
    private val tracer = listOf("ICHOR", "KILLER SPRING", "CLOTGOYLES").associateWith { key ->
        Segmented.toggle(key in bosses.tracers) {
            if (it) bosses.tracers.add(key) else bosses.tracers.remove(key)
        }
    }

    private val nested = mapOf("ICHOR" to listOf(ichorTitle, tracerTitle), "CLOTGOYLES" to listOf(boxTitle, tracerTitle),
        "KILLER SPRING" to listOf(boxTitle, tracerTitle))
    private val nestT = HashMap<String, Float>()

    private fun open(key: String) = (nestT[key] ?: 0f) > 0.9f

    // mania helper \\
    private val helpTitle = "Mania helper"
    private val maniaHelp = Segmented.toggle(bosses.maniaHelper) { bosses.maniaHelper = it }

    // impel right click warning \\
    private val impelTitle = "Impel right click"
    private val impelWarn = Segmented.toggle(bosses.impelWarn) { bosses.impelWarn = it }
    private val clickTitle = "Impel click fix"
    private val impelClick = Segmented.toggle(bosses.impelClick) { bosses.impelClick = it }

    // mob highlight \\
    private val mobTitle = "Mob highlight"
    private val mobOn = Segmented.toggle(bosses.mobHighlight) { bosses.mobHighlight = it }

    // quest xp \\
    private val questTitle = "Quest XP"
    private val quest = Segmented.toggle(slayers.questXp) { slayers.questXp = it }
    private val whereTitle = "Show on"
    private val where = Segmented(listOf("Hud", "Scoreboard"), if (slayers.questBoard) 1 else 0) { slayers.questBoard = it == 1 }.apply { w = 140 }
    private var questExp = if (slayers.questXp) 1f else 0f

    // boss hitbox \\
    private val bossHitboxTitle = "Boss hitbox"
    private val bossHitbox = Segmented.toggle(bosses.bossHitbox) { bosses.bossHitbox = it }
    private val typeTitle = "Hitbox type"
    private val hitboxType = Segmented(listOf("Hollow", "Full"), if (bosses.hitboxFull) 1 else 0) { bosses.hitboxFull = it == 1 }.apply { w = 100 }
    private var hitboxExp = if (bosses.bossHitbox) 1f else 0f

    // steak indicator \\
    private val stakeTitle = "Steak indicator"
    private val stakeOn = Segmented.toggle(bosses.stakeAlert) { bosses.stakeAlert = it }
    private val glowTitle = "Boss outline"
    private val stakeHl = Segmented.toggle(bosses.stakeHl) { bosses.stakeHl = it }
    private val slotTitle = "Steak slot"
    private val stakeSlot = Segmented.toggle(bosses.stakeSlot) { bosses.stakeSlot = it }
    private val stakeChTitle = "Steak crosshair"
    private val stakeCh = Segmented.toggle(bosses.stakeCh) { bosses.stakeCh = it }
    private val textTitle = "Steak now text"
    private val stakeText = Segmented.toggle(bosses.stakeText) { bosses.stakeText = it }
    private var stakeExp = if (bosses.stakeAlert) 1f else 0f

    // phase skip helper \\
    private val skipTitle = "Phase skip helper"
    private val skipOn = Segmented.toggle(skip.on) { skip.on = it }
    private val crossTitle = "Crosshair color"
    private val cross = Segmented.toggle(skip.crosshair) { skip.crosshair = it }
    private val lineTitle = "Line to the boss"
    private val line = Segmented.toggle(skip.line) { skip.line = it }
    private val hideTitle = "Hide clotgoyles"
    private val hide = Segmented.toggle(skip.hideClots) { skip.hideClots = it }
    private val opacity = Stepper(skip.clotOpacity, 0, 100, 10, "%") { skip.clotOpacity = it }
    private val clotHitboxTitle = "Clotgoyle hitbox on aim"
    private val clotHitbox = Segmented.toggle(skip.clotHitbox) { skip.clotHitbox = it }
    private val aims = PhaseSkip.AIMS.map { (key, def) -> key to skipColor(key, def) }
    private val lineColor = skipColor("line", Theme.HUD_ACCENT_RGB)
    private var skipExp = if (skip.on) 1f else 0f
    private var aimT = if (skip.crosshair) 1f else 0f
    private var hideT = if (skip.hideClots) 1f else 0f

    private fun skipColor(key: String, def: Int) = ColorPicker(skip.colors[key], def) { c ->
        if (c == null) skip.colors.remove(key) else skip.colors[key] = c
    }

    // aggro alert \\
    private val aggroTitle = "Aggro alert"
    private val aggroOn = Segmented.toggle(bosses.aggroAlert) { bosses.aggroAlert = it }
    private val warnTitle = "Aggroed"
    private val aggroWarn = Segmented.toggle(bosses.aggroWarn) { bosses.aggroWarn = it }
    private val lootTitle = "Lootshare"
    private val aggroLoot = Segmented.toggle(bosses.aggroLoot) { bosses.aggroLoot = it }
    private var aggroExp = if (bosses.aggroAlert) 1f else 0f
    private val adoptTitle = "Adopt aggroed boss"
    private val adoptOn = Segmented.toggle(bosses.aggroAdopt) { bosses.aggroAdopt = it }

    // chat broadcasts \\
    private val castTitle = "Chat broadcasts"
    private val castOn = Segmented.toggle(bc.on) { bc.on = it }
    private var castExp = if (bc.on) 1f else 0f

    private class Cast(val title: String, val keys: String, val ctrl: Segmented, val field: TextField,
                       val def: String, val save: (String) -> Unit)

    private val casts = listOf(
        cast("Spawn", "{boss} {coords}", bc.spawn, { bc.spawn = it }, bc.spawnMsg, Conf.SPAWN_MSG) { bc.spawnMsg = it },
        cast("Mania", "{n}", bc.mania, { bc.mania = it }, bc.maniaMsg, Conf.MANIA_MSG) { bc.maniaMsg = it },
        cast("Phase fail", "", bc.phase, { bc.phase = it }, bc.phaseMsg, Conf.PHASE_MSG) { bc.phaseMsg = it },
        cast("Lootshare", "{owner}", bc.loot, { bc.loot = it }, bc.lootMsg, Conf.LOOT_MSG) { bc.lootMsg = it },
        cast("Kill time", "{boss} {time}", bc.time, { bc.time = it }, bc.timeMsg, Conf.TIME_MSG) { bc.timeMsg = it },
    )

    private fun cast(title: String, keys: String, now: Conf.Channel, set: (Conf.Channel) -> Unit,
                     msg: String, def: String, save: (String) -> Unit) =
        Cast(title, keys, Segmented(listOf("Off", "Party"), now.ordinal) { set(Conf.Channel.entries[it]) }.apply { w = 100 },
            TextField(def, 100).apply { value = msg }, def, save)

    // page \\
    override fun options() =
        listOf(hudTitle, maniaTitle, helpTitle, impelTitle, clickTitle, mobTitle, questTitle, whereTitle, bossHitboxTitle, typeTitle,
            stakeTitle, glowTitle, slotTitle, stakeChTitle, textTitle,
            skipTitle, crossTitle, lineTitle, hideTitle, clotHitboxTitle,
            aggroTitle, adoptTitle, warnTitle, lootTitle) +
                rows.map { it.m.label } + rows.flatMap { r -> nested[r.m.key].orEmpty().map { "${r.m.label} $it" } } +
                listOf(castTitle) + casts.map { "${it.title} broadcast" }

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val y = drawHud(ctx, font, left, right, top, mouseX, mouseY, dt)
        val y2 = drawHelper(ctx, font, left, right, y, mouseX, mouseY, dt)
        val y3 = drawHitbox(ctx, font, left, right, y2, mouseX, mouseY, dt)
        val y4 = drawStake(ctx, font, left, right, y3, mouseX, mouseY, dt)
        val y5 = drawSkip(ctx, font, left, right, y4, mouseX, mouseY, dt)
        val y6 = drawAggro(ctx, font, left, right, y5, mouseX, mouseY, dt)
        return drawCasts(ctx, font, left, right, y6, mouseX, mouseY, dt)
    }

    private fun drawHud(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                        mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, hudTitle, "shows the vampire boss's mechanics on Hud", hud.w, hud.h)
        hud.x = row.ctrlX
        hud.y = row.ctrlY
        val mainB = row.bottom

        exp = Fx.approach(exp, if (bosses.hud) 1f else 0f, dt, 12f)
        for (k in tracer.keys) {
            val target = if (k in bosses.hidden) 0f else 1f
            nestT[k] = Fx.approach(nestT[k] ?: target, target, dt, 12f)
        }
        val full = 10 + ROW + rows.size * ROW + nestT.values.sumOf { 2 * (ROW * it).toInt() }
        val bottom = mainB + (full * exp).toInt()

        if (exp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * exp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, hudTitle, row)
        hud.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, exp)
            var y = mainB + 10
            y = sub(ctx, font, left, right, y, maniaTitle, maniaWarn, a, mouseX, mouseY, dt)
            for (r in rows) {
                r.color.x = right - r.toggle.w - 4 - r.color.w
                r.color.y = y
                r.color.draw(ctx, mouseX, mouseY, dt)
                val py = y
                y = sub(ctx, font, left, right, y, r.m.label, r.toggle, a, mouseX, mouseY, dt)
                val t = nestT[r.m.key] ?: 0f
                when (r.m.key) {
                    "ICHOR" -> y = subSubAnim(ctx, font, left, right, y, ichorTitle, ichorPre, a, t, mouseX, mouseY, dt)
                    "CLOTGOYLES" -> y = subSubAnim(ctx, font, left, right, y, boxTitle, clotBox, a, t, mouseX, mouseY, dt)
                    "KILLER SPRING" -> y = subSubAnim(ctx, font, left, right, y, boxTitle, springBox, a, t, mouseX, mouseY, dt)
                }
                tracer[r.m.key]?.let { y = subSubAnim(ctx, font, left, right, y, tracerTitle, it, a, t, mouseX, mouseY, dt) }
                val end = y - ROW + 10
                if (end > py + ROW - 4) ctx.fill(left + 14, py + ROW - 4, left + 16, end, a or Theme.ACCENT_RGB)
            }
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun drawHelper(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                           mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, helpTitle,
            "highlights your mania's safe ring, color is from Mechanics Hud", maniaHelp.w, maniaHelp.h)
        maniaHelp.x = row.ctrlX
        maniaHelp.y = row.ctrlY
        Rows.drawText(ctx, font, left, top, helpTitle, row)
        maniaHelp.draw(ctx, font, mouseX, mouseY, dt)
        val r2 = Rows.option(ctx, font, left, right, row.bottom + 14, impelTitle,
            "warns to right click when an entity is in your crosshair during a click impel", impelWarn.w, impelWarn.h)
        impelWarn.x = r2.ctrlX
        impelWarn.y = r2.ctrlY
        impelWarn.draw(ctx, font, mouseX, mouseY, dt)
        val r3 = Rows.option(ctx, font, left, right, r2.bottom + 14, clickTitle,
            "if you turn and click in the same tick, mc sends your click with the old angle and the impel doesn't count. this sends the click 1 tick later. §c⚠ use at your own risk", impelClick.w, impelClick.h)
        impelClick.x = r3.ctrlX
        impelClick.y = r3.ctrlY
        impelClick.draw(ctx, font, mouseX, mouseY, dt)
        val r4 = Rows.option(ctx, font, left, right, r3.bottom + 14, mobTitle,
            "outlines thralls, splatters and fledglings, uses the accent color", mobOn.w, mobOn.h)
        mobOn.x = r4.ctrlX
        mobOn.y = r4.ctrlY
        mobOn.draw(ctx, font, mouseX, mouseY, dt)
        return drawQuest(ctx, font, left, right, r4.bottom + 14, mouseX, mouseY, dt)
    }

    private fun drawQuest(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                          mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, questTitle,
            "hypixel shows kills instead of xp, this shows your real quest xp and which kill will spawn the boss", quest.w, quest.h)
        quest.x = row.ctrlX
        quest.y = row.ctrlY
        val mainB = row.bottom
        questExp = Fx.approach(questExp, if (slayers.questXp) 1f else 0f, dt, 12f)
        val full = 10 + ROW
        val bottom = mainB + (full * questExp).toInt()

        if (questExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * questExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, questTitle, row)
        quest.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, questExp)
            sub(ctx, font, left, right, mainB + 10, whereTitle, where, a, mouseX, mouseY, dt)
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun drawHitbox(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                           mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, bossHitboxTitle, "shows boss's hitbox, uses the accent color", bossHitbox.w, bossHitbox.h)
        bossHitbox.x = row.ctrlX
        bossHitbox.y = row.ctrlY
        val mainB = row.bottom
        hitboxExp = Fx.approach(hitboxExp, if (bosses.bossHitbox) 1f else 0f, dt, 12f)
        val full = 10 + ROW
        val bottom = mainB + (full * hitboxExp).toInt()

        if (hitboxExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * hitboxExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, bossHitboxTitle, row)
        bossHitbox.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, hitboxExp)
            sub(ctx, font, left, right, mainB + 10, typeTitle, hitboxType, a, mouseX, mouseY, dt)
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun drawStake(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                          mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, stakeTitle,
            "outlines the boss and highlights your steak slot when you can use it", stakeOn.w, stakeOn.h)
        stakeOn.x = row.ctrlX
        stakeOn.y = row.ctrlY
        val mainB = row.bottom
        stakeExp = Fx.approach(stakeExp, if (bosses.stakeAlert) 1f else 0f, dt, 12f)
        val full = 10 + 4 * ROW
        val bottom = mainB + (full * stakeExp).toInt()

        if (stakeExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * stakeExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, stakeTitle, row)
        stakeOn.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, stakeExp)
            var y = sub(ctx, font, left, right, mainB + 10, glowTitle, stakeHl, a, mouseX, mouseY, dt)
            y = sub(ctx, font, left, right, y, slotTitle, stakeSlot, a, mouseX, mouseY, dt)
            y = sub(ctx, font, left, right, y, stakeChTitle, stakeCh, a, mouseX, mouseY, dt)
            sub(ctx, font, left, right, y, textTitle, stakeText, a, mouseX, mouseY, dt)
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun drawSkip(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                         mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, skipTitle,
            "helps you hit the boss between manias and shows when stonewrath will happen\n" +
                    "note: a phase skip is reaching the next mania before stonewrath\n" +
                    "hidden clotgoyles have no tracer or highlight", skipOn.w, skipOn.h)
        skipOn.x = row.ctrlX
        skipOn.y = row.ctrlY
        val mainB = row.bottom
        skipExp = Fx.approach(skipExp, if (skip.on) 1f else 0f, dt, 12f)
        aimT = Fx.approach(aimT, if (skip.crosshair) 1f else 0f, dt, 12f)
        hideT = Fx.approach(hideT, if (skip.hideClots) 1f else 0f, dt, 12f)
        val aimH = (ROW * aimT).toInt()
        val hideH = (2 * ROW * hideT).toInt()
        val full = 10 + 3 * ROW + aimH + hideH
        val bottom = mainB + (full * skipExp).toInt()

        if (skipExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * skipExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, skipTitle, row)
        skipOn.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full - hideH, skipExp)
            var y = sub(ctx, font, left, right, mainB + 10, crossTitle, cross, a, mouseX, mouseY, dt)
            if (aimH > 0) {
                val ay = y - ROW + aimH
                ctx.enableScissor(left - 6, y - 4, right + 6, y + aimH)
                ctx.fill(left + 14, ay - 4, left + 16, ay + 10, a or Theme.ACCENT_RGB)
                ctx.fill(left + 16, ay + 8, left + 24, ay + 10, a or Theme.ACCENT_RGB)
                ctx.text(font, "colors", left + 28, ay + 5, a or Theme.HINT_RGB, Theme.SHADOW)
                var x = right
                for ((label, color) in aims.asReversed()) {
                    color.x = x - color.w
                    color.y = ay
                    color.draw(ctx, mouseX, mouseY, dt)
                    x = color.x - 2 - font.width(label)
                    ctx.text(font, label, x, ay + 5, a or Theme.HINT_RGB, Theme.SHADOW)
                    x -= 8
                }
                ctx.disableScissor()
            }
            y += aimH
            lineColor.x = right - line.w - 4 - lineColor.w
            lineColor.y = y
            lineColor.draw(ctx, mouseX, mouseY, dt)
            y = sub(ctx, font, left, right, y, lineTitle, line, a, mouseX, mouseY, dt)
            y = sub(ctx, font, left, right, y, hideTitle, hide, a, mouseX, mouseY, dt)
            if (hideH > 0) {
                val oy = y - 2 * ROW + hideH
                ctx.enableScissor(left - 6, y - 4, right + 6, y + hideH)
                ctx.fill(left + 14, oy - 4, left + 16, oy + ROW + 10, a or Theme.ACCENT_RGB)
                ctx.fill(left + 16, oy + 8, left + 24, oy + 10, a or Theme.ACCENT_RGB)
                ctx.text(font, "opacity", left + 28, oy + 5, a or Theme.HINT_RGB, Theme.SHADOW)
                opacity.x = right - opacity.w
                opacity.y = oy
                opacity.draw(ctx, font, mouseX, mouseY, dt)
                Rows.subSub(ctx, font, left, right, oy + ROW, clotHitboxTitle, clotHitbox, a, mouseX, mouseY, dt)
                ctx.disableScissor()
            }
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun drawAggro(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                          mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, aggroTitle,
            "a notification for a boss you've hit, when it targets you and your lootshare, the drop roll is at 1/5 rate, so you might get nothing", aggroOn.w, aggroOn.h)
        aggroOn.x = row.ctrlX
        aggroOn.y = row.ctrlY
        val mainB = row.bottom
        aggroExp = Fx.approach(aggroExp, if (bosses.aggroAlert) 1f else 0f, dt, 12f)
        val full = 10 + 2 * ROW
        val bottom = mainB + (full * aggroExp).toInt()

        if (aggroExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * aggroExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, aggroTitle, row)
        aggroOn.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, aggroExp)
            val y = sub(ctx, font, left, right, mainB + 10, warnTitle, aggroWarn, a, mouseX, mouseY, dt)
            sub(ctx, font, left, right, y, lootTitle, aggroLoot, a, mouseX, mouseY, dt)
            ctx.disableScissor()
        }

        val r2 = Rows.option(ctx, font, left, right, bottom + 14, adoptTitle,
            "hud and helpers follow someone else's boss while it's on you", adoptOn.w, adoptOn.h)
        adoptOn.x = r2.ctrlX
        adoptOn.y = r2.ctrlY
        adoptOn.draw(ctx, font, mouseX, mouseY, dt)
        return r2.bottom + 14
    }

    private fun drawCasts(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                          mouseX: Int, mouseY: Int, dt: Float): Int {
        val row = Rows.layout(font, left, right, top, castTitle,
            "sends your boss's spawn, manias, phase fails, lootshare and kill time to party chat", castOn.w, castOn.h)
        castOn.x = row.ctrlX
        castOn.y = row.ctrlY
        val mainB = row.bottom
        castExp = Fx.approach(castExp, if (bc.on) 1f else 0f, dt, 12f)
        val full = 10 + casts.size * 2 * ROW
        val bottom = mainB + (full * castExp).toInt()

        if (castExp > 0f) ctx.fill(left - 6, top - 5, right + 6, bottom + 6, ((0x14 * castExp).toInt() shl 24) or Theme.INK_RGB)
        Rows.drawText(ctx, font, left, top, castTitle, row)
        castOn.draw(ctx, font, mouseX, mouseY, dt)

        if (bottom > mainB) {
            val a = Rows.beginGroup(ctx, left, right, mainB, bottom, full, castExp)
            var y = mainB + 10
            for (c in casts) {
                val py = y
                y = sub(ctx, font, left, right, y, c.title, c.ctrl, a, mouseX, mouseY, dt)
                y = subField(ctx, font, left, right, y, if (c.keys.isEmpty()) "message" else "message  ${c.keys}",
                    c.field, a, mouseX, mouseY, dt)
                ctx.fill(left + 14, py + ROW - 4, left + 16, y - ROW + 10, a or Theme.ACCENT_RGB)
            }
            ctx.disableScissor()
        }
        return bottom + 14
    }

    private fun subField(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, y: Int, label: String,
                         field: TextField, a: Int, mouseX: Int, mouseY: Int, dt: Float): Int {
        ctx.fill(left + 16, y + 8, left + 24, y + 10, a or Theme.ACCENT_RGB)
        ctx.text(font, label, left + 28, y + 5, a or Theme.HINT_RGB, Theme.SHADOW)
        field.w = 150
        field.x = right - field.w
        field.y = y
        field.draw(ctx, mouseX, mouseY, dt)
        return y + ROW
    }

    // input \\
    override fun click(mx: Double, my: Double): Boolean {
        var onField = false
        if (castExp > 0.9f) {
            for (c in casts) if (c.field.click(mx, my)) onField = true
        } else casts.forEach { it.field.unfocus() }
        if (onField) return true
        return hud.click(mx, my) || maniaHelp.click(mx, my) || impelWarn.click(mx, my) || impelClick.click(mx, my) ||
                mobOn.click(mx, my) || quest.click(mx, my) || (questExp > 0.9f && where.click(mx, my)) || bossHitbox.click(mx, my) ||
                (hitboxExp > 0.9f && hitboxType.click(mx, my)) || stakeOn.click(mx, my) ||
                (stakeExp > 0.9f && (stakeHl.click(mx, my) || stakeSlot.click(mx, my) || stakeCh.click(mx, my) || stakeText.click(mx, my))) ||
                skipOn.click(mx, my) || (skipExp > 0.9f && (cross.click(mx, my) || line.click(mx, my) ||
                hide.click(mx, my) || (hideT > 0.9f && (opacity.click(mx, my) || clotHitbox.click(mx, my))) ||
                lineColor.click(mx, my) || (aimT > 0.9f && aims.any { it.second.click(mx, my) }))) || aggroOn.click(mx, my) ||
                (aggroExp > 0.9f && (aggroWarn.click(mx, my) || aggroLoot.click(mx, my))) || adoptOn.click(mx, my) || castOn.click(mx, my) ||
                (castExp > 0.9f && casts.any { it.ctrl.click(mx, my) }) || (exp> 0.9f && (maniaWarn.click(mx, my) || (open("ICHOR") && ichorPre.click(mx, my))
                || (open("CLOTGOYLES") && clotBox.click(mx, my)) || (open("KILLER SPRING") && springBox.click(mx, my))
                || tracer.any { (k, s) -> open(k) && s.click(mx, my) } || rows.any { it.color.click(mx, my) || it.toggle.click(mx, my) }))
    }

    override fun keyPressed(event: KeyEvent) = casts.any { it.field.keyPressed(event) }.also { if (it) sync() }
    override fun charTyped(event: CharacterEvent) = casts.any { it.field.charTyped(event) }.also { if (it) sync() }
    override fun typing() = casts.any { it.field.focused }
    override fun unfocus() = casts.forEach { it.field.unfocus() }
    override fun drag(event: MouseButtonEvent, dx: Double, dy: Double) = casts.any { it.field.drag(event, dx, dy) }

    // saves every message
    private fun sync() = casts.forEach { c -> c.save(c.field.value.trim().ifEmpty { c.def }) }
}
