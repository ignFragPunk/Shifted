package com.frag.shifted.client.gui.pages

import com.frag.shifted.client.config.Conf
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.features.vampire.Bloodfiend
import com.frag.shifted.client.gui.Fx
import com.frag.shifted.client.gui.Theme
import com.frag.shifted.client.gui.pages.Rows.ROW
import com.frag.shifted.client.gui.pages.Rows.sub
import com.frag.shifted.client.gui.pages.Rows.subSubAnim
import com.frag.shifted.client.gui.widgets.ColorPicker
import com.frag.shifted.client.gui.widgets.Segmented
import com.frag.shifted.client.gui.widgets.TextField
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent

// the mechanics hud, the mania helper and the chat broadcasts
class VampirePage : Page {
    private val bosses get() = ConfManager.config.bosses
    private val bc get() = ConfManager.config.broadcast

    // mechanics hud \\
    private val hudTitle = "Mechanics Hud"
    private val hud = Segmented(listOf("Off", "On"), if (bosses.hud) 1 else 0) { bosses.hud = it == 1 }.apply { w = 100 }
    private var exp = if (bosses.hud) 1f else 0f

    // one on/off and color per mechanic
    private class Row(val m: Bloodfiend.Mechanic, val toggle: Segmented, val color: ColorPicker)
    private val rows = Bloodfiend.MECHANICS.map { m ->
        Row(m,
            Segmented(listOf("Off", "On"), if (m.key in bosses.hidden) 0 else 1) { i ->
                if (i == 1) bosses.hidden.remove(m.key) else bosses.hidden.add(m.key)
            }.apply { w = 70 },
            ColorPicker(bosses.colors[m.key], m.color) { c ->
                if (c == null) bosses.colors.remove(m.key) else bosses.colors[m.key] = c
            })
    }

    private val maniaTitle = "Mania ending warning"
    private val maniaWarn = Segmented(listOf("Off", "On"), if (bosses.maniaLastRing) 1 else 0) { bosses.maniaLastRing = it == 1 }
        .apply { w = 100 }

    private val ichorTitle = "early warning"
    private val ichorPre = Segmented(listOf("Off", "5s", "10s"), when (bosses.ichorPredict) { 5 -> 1; 10 -> 2; else -> 0 }) {
        bosses.ichorPredict = when (it) { 1 -> 5; 2 -> 10; else -> 0 }
    }.apply { w = 100 }

    private val boxTitle = "landing box"
    private val clotBox = Segmented(listOf("Off", "On"), if (bosses.clotBox) 1 else 0) { bosses.clotBox = it == 1 }.apply { w = 100 }
    private val springBox = Segmented(listOf("Off", "On"), if (bosses.springBox) 1 else 0) { bosses.springBox = it == 1 }.apply { w = 100 }

    private val tracerTitle = "tracer"
    private val tracer = listOf("ICHOR", "KILLER SPRING", "CLOTGOYLES").associateWith { key ->
        Segmented(listOf("Off", "On"), if (key in bosses.tracers) 1 else 0) {
            if (it == 1) bosses.tracers.add(key) else bosses.tracers.remove(key)
        }.apply { w = 100 }
    }

    private val nestT = HashMap<String, Float>()

    private fun open(key: String) = (nestT[key] ?: 0f) > 0.9f

    // mania helper \\
    private val helpTitle = "Mania helper"
    private val maniaHelp = Segmented(listOf("Off", "On"), if (bosses.maniaHelper) 1 else 0) { bosses.maniaHelper = it == 1 }
        .apply { w = 100 }

    // impel right click warning \\
    private val impelTitle = "Impel right click"
    private val impelWarn = Segmented(listOf("Off", "On"), if (bosses.impelWarn) 1 else 0) { bosses.impelWarn = it == 1 }
        .apply { w = 100 }

    // aggro alert \\
    private val aggroTitle = "Aggro alert"
    private val aggroOn = Segmented(listOf("Off", "On"), if (bosses.aggroAlert) 1 else 0) { bosses.aggroAlert = it == 1 }
        .apply { w = 100 }
    private val warnTitle = "Aggroed"
    private val aggroWarn = Segmented(listOf("Off", "On"), if (bosses.aggroWarn) 1 else 0) { bosses.aggroWarn = it == 1 }
        .apply { w = 100 }
    private val lootTitle = "Lootshare"
    private val aggroLoot = Segmented(listOf("Off", "On"), if (bosses.aggroLoot) 1 else 0) { bosses.aggroLoot = it == 1 }
        .apply { w = 100 }
    private var aggroExp = if (bosses.aggroAlert) 1f else 0f
    private val adoptTitle = "Adopt aggroed boss"
    private val adoptOn = Segmented(listOf("Off", "On"), if (bosses.aggroAdopt) 1 else 0) { bosses.aggroAdopt = it == 1 }
        .apply { w = 100 }

    // chat broadcasts \\
    private val castTitle = "Chat broadcasts"
    private val castOn = Segmented(listOf("Off", "On"), if (bc.on) 1 else 0) { bc.on = it == 1 }.apply { w = 100 }
    private var castExp = if (bc.on) 1f else 0f

    private class Cast(val title: String, val keys: String, val ctrl: Segmented, val field: TextField,
                       val def: String, val save: (String) -> Unit)

    private val casts = listOf(
        cast("Spawn", "{boss} {coords}", bc.spawn, { bc.spawn = it }, bc.spawnMsg, "{coords} - {boss} spawned") { bc.spawnMsg = it },
        cast("Mania", "{n}", bc.mania, { bc.mania = it }, bc.maniaMsg, "Mania {n}") { bc.maniaMsg = it },
        cast("Phase fail", "", bc.phase, { bc.phase = it }, bc.phaseMsg, "Phase skip failed") { bc.phaseMsg = it },
        cast("Lootshare", "{owner}", bc.loot, { bc.loot = it }, bc.lootMsg, "Lootshare on {owner}'s boss secured") { bc.lootMsg = it },
    )

    private fun cast(title: String, keys: String, now: Conf.Channel, set: (Conf.Channel) -> Unit,
                     msg: String, def: String, save: (String) -> Unit) =
        Cast(title, keys, Segmented(listOf("Off", "Party"), now.ordinal) { set(Conf.Channel.entries[it]) }.apply { w = 100 },
            TextField(def, 100).apply { value = msg }, def, save)

    // page \\
    override fun options() =
        listOf(hudTitle, maniaTitle, "Ichor early warning", "Clotgoyles landing box", "Killer Spring landing box",
            "Ichor tracer", "Killer Spring tracer", "Clotgoyles tracer", helpTitle, impelTitle, aggroTitle, adoptTitle, warnTitle, lootTitle,) +
                Bloodfiend.MECHANICS.map { it.label } +
                listOf(castTitle) + casts.map { "${it.title} broadcast" }

    override fun draw(ctx: GuiGraphicsExtractor, font: Font, left: Int, right: Int, top: Int,
                      mouseX: Int, mouseY: Int, dt: Float): Int {
        val y = drawHud(ctx, font, left, right, top, mouseX, mouseY, dt)
        val y2 = drawHelper(ctx, font, left, right, y, mouseX, mouseY, dt)
        val y3 = drawAggro(ctx, font, left, right, y2, mouseX, mouseY, dt)
        return drawCasts(ctx, font, left, right, y3, mouseX, mouseY, dt)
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
            ctx.enableScissor(left - 6, mainB, right + 6, bottom + 1)
            val a = (255 * exp).toInt() shl 24
            ctx.fill(left + 2, mainB + 2, left + 4, mainB + full - ROW + 10, a or Theme.ACCENT_RGB)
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
        return r2.bottom + 14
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
            ctx.enableScissor(left - 6, mainB, right + 6, bottom + 1)
            val a = (255 * aggroExp).toInt() shl 24
            ctx.fill(left + 2, mainB + 2, left + 4, mainB + full - ROW + 10, a or Theme.ACCENT_RGB)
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
            "sends your boss's spawn, manias, phase fails and lootshare to party chat", castOn.w, castOn.h)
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
            ctx.enableScissor(left - 6, mainB, right + 6, bottom + 1)
            val a = (255 * castExp).toInt() shl 24
            ctx.fill(left + 2, mainB + 2, left + 4, mainB + full - ROW + 10, a or Theme.ACCENT_RGB)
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
        return hud.click(mx, my) || maniaHelp.click(mx, my) || impelWarn.click(mx, my) || aggroOn.click(mx, my) ||
                (aggroExp > 0.9f && (aggroWarn.click(mx, my) || aggroLoot.click(mx, my))) ||
                adoptOn.click(mx, my) || castOn.click(mx, my) ||
                (castExp > 0.9f && casts.any { it.ctrl.click(mx, my) }) ||
                (exp > 0.9f && (maniaWarn.click(mx, my) || (open("ICHOR") && ichorPre.click(mx, my))
                        || (open("CLOTGOYLES") && clotBox.click(mx, my)) || (open("KILLER SPRING") && springBox.click(mx, my))
                        || tracer.any { (k, s) -> open(k) && s.click(mx, my) }
                        || rows.any { it.color.click(mx, my) || it.toggle.click(mx, my) }))
    }

    override fun keyPressed(event: KeyEvent) = casts.any { it.field.keyPressed(event) }.also { if (it) sync() }
    override fun charTyped(event: CharacterEvent) = casts.any { it.field.charTyped(event) }.also { if (it) sync() }
    override fun typing() = casts.any { it.field.focused }
    override fun unfocus() = casts.forEach { it.field.unfocus() }
    override fun drag(event: MouseButtonEvent, dx: Double, dy: Double) = casts.any { it.field.drag(event, dx, dy) }

    // saves every message
    private fun sync() = casts.forEach { c -> c.save(c.field.value.trim().ifEmpty { c.def }) }
}
