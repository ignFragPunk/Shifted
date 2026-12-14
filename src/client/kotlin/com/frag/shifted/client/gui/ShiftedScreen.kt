package com.frag.shifted.client.gui

import com.frag.shifted.Shifted
import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.pages.LootPage
import com.frag.shifted.client.gui.pages.Page
import com.frag.shifted.client.gui.pages.RiftPage
import com.frag.shifted.client.gui.pages.SettingsPage
import com.frag.shifted.client.gui.pages.SlayersPage
import com.frag.shifted.client.gui.pages.VampirePage
import com.frag.shifted.client.gui.pages.VisualPage
import com.frag.shifted.client.gui.widgets.ColorPicker
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.CharacterEvent
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.renderer.RenderPipelines
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvents
import java.nio.file.Path
import kotlin.math.roundToInt
import kotlin.math.sqrt

// the /shifted gui
class ShiftedScreen(private val parent: Screen? = null) : Screen(Component.literal("Shifted")) {

    private companion object {
        const val PAD = 40
        const val PANEL_W = 700
        const val COLLAPSED = 44f
        const val EXPANDED = 170f
        const val ROW_H = 32
        const val SPEED = 6f
        const val FONT_H = 9
        const val WIDE_MIN = 420

        fun icon(name: String): Identifier = Shifted.id("textures/gui/icons/$name.png")
    }

    // tabs
    private data class Tab(val name: String, val icon: Identifier, val desc: String, val page: Page, val mono: Boolean = false)

    private val tabs = listOf(
        Tab("Vampire", icon("vampire"), "mania, tracers, mechanics Hud and broadcasters", VampirePage()),
        Tab("Slayers", icon("slayers"), "boss mechanics and bosses per hour", SlayersPage(), mono = true),
        Tab("Rift", icon("rift"), "ubik reminder and crux helper", RiftPage()),
        Tab("Loot", icon("loot"), "magic find chance displayer", LootPage()),
        Tab("Visual", icon("visual"), "item renamer and nausea remover", VisualPage()),
        Tab("Settings", icon("settings"), "import/export config", SettingsPage(this), mono = true),
    )

    // sidebar \\
    private var tab = ConfManager.config.general.lastTab.coerceIn(0, tabs.size - 1)
    private var sidebar = COLLAPSED
    private val hoverT = FloatArray(tabs.size)
    private val glow = Array(tabs.size) { Glow() }
    private val tabScroll = ScrollArea()
    private val listTop = PAD + 18

    private val contentScroll = ScrollArea()
    private var resultsTop = 0

    // search box \\
    private lateinit var search: EditBox
    private var query = ""
    private var searchT = 0f
    private var searchW = 120f
    private var traceT = 0f
    private var traceStart = 0L
    private var wasHovered = false
    private var pillX = 0
    private var pillY = 0
    private var pillW = 0

    private var lastNanos = System.nanoTime()
    private val openedAt = System.nanoTime()
    private val version = FabricLoader.getInstance().getModContainer("shifted")
        .map { it.metadata.version.friendlyString }.orElse("?")

    // layout \\
    private fun panelW() = minOf(PANEL_W, width - 2 * PAD)
    private fun wide() = panelW() >= WIDE_MIN
    private fun panelX() = (width - panelW()) / 2
    private fun rowTop(i: Int) = listTop + i * ROW_H - tabScroll.offset.toInt()

    private fun rowHit(mx: Double, my: Double, i: Int): Boolean {
        if (!tabScroll.isOver(mx, my, panelX(), panelX() + sidebar.toInt())) return false
        val ry = rowTop(i)
        return my >= ry && my < ry + ROW_H
    }

    private fun onSearch(mx: Double, my: Double) =
        search.visible && mx >= pillX && mx < pillX + pillW && my >= pillY && my < pillY + 18

    override fun init() {
        search = EditBox(font, 0, 0, 140, 16, Component.literal("Search"))
        search.isBordered = false
        search.value = query
        search.setResponder { text ->
            query = text.trim()
            contentScroll.target = 0f
            contentScroll.offset = 0f
        }
        addRenderableWidget(search)
    }

    override fun setInitialFocus() {}

    override fun onClose() {
        ColorPicker.close()
        ConfManager.save()
        minecraft.gui.setScreen(parent)
    }

    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, delta: Float) {
        val x = panelX()
        val y = PAD
        val x2 = x + panelW()
        val y2 = height - PAD

        drawFrame(ctx, x, y, x2, y2)
        val dt = frameDt()
        val sw = updateSidebar(x, y, y2, mouseX, mouseY, dt)
        val cx = x + (if (wide()) EXPANDED else COLLAPSED).toInt() + 24

        val textMax = drawSearch(ctx, x, y, x2, sw, cx, mouseX, mouseY, dt)
        ctx.text(font, fit(tabs[tab].name, textMax), cx, y + 24, Theme.TEXT, Theme.SHADOW)
        ctx.text(font, fit(tabs[tab].desc, textMax), cx, y + 36, Theme.HINT, Theme.SHADOW)
        drawContent(ctx, cx, y, x2, y2, mouseX, mouseY, dt)
        drawDivider(ctx, cx, y, x2)
        drawSidebar(ctx, x, y, y2, sw, mouseX, mouseY, dt)

        super.extractRenderState(ctx, mouseX, mouseY, delta)
        ColorPicker.open?.drawPopup(ctx, font, width, height)
    }

    // seconds since the last frame
    private fun frameDt(): Float {
        val now = System.nanoTime()
        val dt = ((now - lastNanos) / 1_000_000_000.0).toFloat().coerceAtMost(0.1f)
        lastNanos = now
        return dt
    }

    private fun drawFrame(ctx: GuiGraphicsExtractor, x: Int, y: Int, x2: Int, y2: Int) {
        roundRect(ctx, x, y, x2, y2, 6, 0x33C8D0E0.toInt())
        roundRect(ctx, x + 3, y + 3, x2 - 3, y2 - 3, 4, 0x77C8D0E0.toInt())
        roundRect(ctx, x + 4, y + 4, x2 - 4, y2 - 4, 3, Theme.PANEL)
    }

    // scrolls the tab list and slides the sidebar open on hover
    private fun updateSidebar(x: Int, y: Int, y2: Int, mouseX: Int, mouseY: Int, dt: Float): Int {
        tabScroll.viewTop = listTop
        tabScroll.viewH = (y2 - 4) - tabScroll.viewTop
        tabScroll.contentH = tabs.size * ROW_H
        tabScroll.update(dt)
        val sw = sidebar.roundToInt()
        val trigger = if (sidebar > COLLAPSED + 1f) sw else COLLAPSED.toInt()
        val hovering = mouseX >= x && mouseX < x + trigger && mouseY >= y && mouseY < y2
        sidebar = Fx.approach(sidebar, if (wide() || hovering) EXPANDED else COLLAPSED, dt, SPEED)
        return sw
    }

    private fun drawSearch(ctx: GuiGraphicsExtractor, x: Int, y: Int, x2: Int, sw: Int, cx: Int,
                           mouseX: Int, mouseY: Int, dt: Float): Int {
        val active = search.isFocused || query.isNotEmpty()
        val right = x2 - 16
        val hovered = mouseX >= right - searchW.toInt() && mouseX < right && mouseY >= y + 20 && mouseY < y + 38
        if (hovered && !wasHovered) traceStart = System.currentTimeMillis()
        wasHovered = hovered
        searchT = Fx.approach(searchT, if (active) 1f else 0f, dt, 12f)
        traceT = Fx.approach(traceT, if (hovered && !active) 1f else 0f, dt, 12f)
        searchW = Fx.approach(searchW, if (active) 170f else 120f, dt, 10f)

        val bw = minOf(searchW.roundToInt(), right - cx)
        val bx = right - bw
        val by = y + 20
        pillX = bx
        pillY = by
        pillW = bw
        search.x = bx + 6
        search.y = by + 5
        search.width = bw - 12
        search.visible = bx >= x + sw + 4
        if (search.visible) {
            ctx.fill(bx, by, bx + bw, by + 18, Theme.FIELD)
            Fx.glass(ctx, bx, by, bx + bw, by + 18, (40 * searchT).toInt(), Theme.INK_RGB)
            Fx.outline(ctx, bx, by, bx + bw, by + 18, Theme.OUTLINE)
            Fx.outline(ctx, bx, by, bx + bw, by + 18, ((0x90 * searchT).toInt() shl 24) or Theme.ACCENT_RGB) // focused
            if (traceT > 0f) Fx.borderTrace(ctx, bx, by, bx + bw, by + 18, Theme.ACCENT_RGB, traceT, startMs = traceStart) // hovered
            search.setTextColor(Theme.TEXT)
            search.setTextShadow(Theme.SHADOW)
            if (search.value.isEmpty() && !search.isFocused) ctx.text(font, "Search settings...", search.x, search.y, Theme.HINT, Theme.SHADOW)
        }
        return if (search.visible) bx - 8 - cx else right - cx
    }

    private fun drawContent(ctx: GuiGraphicsExtractor, cx: Int, y: Int, x2: Int, y2: Int, mouseX: Int, mouseY: Int, dt: Float) {
        val right = x2 - 16
        val top = y + 58
        contentScroll.viewTop = top
        contentScroll.viewH = (y2 - 8) - top
        contentScroll.update(dt)
        ctx.enableScissor(cx - 6, top, x2 - 4, top + contentScroll.viewH)
        val startY = top + 6 - contentScroll.offset.toInt()
        resultsTop = startY
        val endY = if (query.isEmpty()) tabs[tab].page.draw(ctx, font, cx, right, startY, mouseX, mouseY, dt)
        else drawResults(ctx, cx, right, startY, mouseX, mouseY)
        ctx.disableScissor()
        contentScroll.contentH = endY - startY + 12
        contentScroll.drawBar(ctx, x2 - 9)
    }

    private fun drawDivider(ctx: GuiGraphicsExtractor, cx: Int, y: Int, x2: Int) {
        val open = Fx.easeOut(((System.nanoTime() - openedAt) / 1_000_000_000.0f) / 0.6f)
        val lineY = y + 50
        val end = x2 - 16
        ctx.fill(cx, lineY, end, lineY + 1, (0x40 shl 24) or Theme.ACCENT_RGB)
        ctx.fill(cx, lineY, cx + ((end - cx) * open).toInt(), lineY + 1, Theme.ACCENT)
    }

    private fun drawSidebar(ctx: GuiGraphicsExtractor, x: Int, y: Int, y2: Int, sw: Int, mouseX: Int, mouseY: Int, dt: Float) {
        ctx.fill(x + 4, y + 4, x + sw, y2 - 4, Theme.bg(0xFF, 0x0E0F18))
        ctx.fill(x + sw, y + 4, x + sw + 1, y2 - 4, Theme.OUTLINE)

        val t = ((sidebar - COLLAPSED) / (EXPANDED - COLLAPSED)).coerceIn(0f, 1f)
        val labelT = ((t - 0.5f) / 0.5f).coerceIn(0f, 1f)
        val labelColor = ((labelT * 255).toInt() shl 24) or Theme.TEXT_RGB
        if (t > 0.5f) {
            ctx.text(font, Component.literal("Shifted"), x + 14, y + 8, labelColor, Theme.SHADOW)
            ctx.text(font, Component.literal("v$version"), x + sw - 8 - font.width("v$version"), y + 8,
                ((labelT * 0x80).toInt() shl 24) or Theme.HINT_RGB, Theme.SHADOW)
        }

        ctx.enableScissor(x + 4, tabScroll.viewTop, x + sw, tabScroll.viewTop + tabScroll.viewH)
        for (i in tabs.indices) drawTabRow(ctx, i, x, sw, mouseX, mouseY, dt)
        if (labelT > 0.02f) for (i in tabs.indices) {
            ctx.text(font, Component.literal(tabs[i].name), x + COLLAPSED.toInt() + 6, rowTop(i) + (ROW_H - FONT_H) / 2, labelColor, Theme.SHADOW)
        }
        ctx.disableScissor()
        tabScroll.drawBar(ctx, x + sw - 3)
    }

    private fun drawTabRow(ctx: GuiGraphicsExtractor, i: Int, x: Int, sw: Int, mouseX: Int, mouseY: Int, dt: Float) {
        val ry = rowTop(i)
        val hot = rowHit(mouseX.toDouble(), mouseY.toDouble(), i)
        hoverT[i] = Fx.approach(hoverT[i], if (hot) 1f else 0f, dt, 14f)
        glow[i].update(mouseX, mouseY, hot, dt)
        if (i == tab) {
            ctx.fill(x + 4, ry, x + sw, ry + ROW_H, Theme.bg(0xFF, 0x1C1E2E))
            ctx.fill(x + 4, ry, x + 6, ry + ROW_H, Theme.ACCENT)
        }
        val h = hoverT[i]
        if (h > 0f) {
            Fx.hover(ctx, x + 4, ry, x + sw, ry + ROW_H, h, glow[i])
            val mid = (x + 4 + x + sw) / 2
            val half = ((sw - 4) / 2f * h).toInt()
            ctx.fill(mid - half, ry + ROW_H - 1, mid + half, ry + ROW_H, ((255 * h).toInt() shl 24) or Theme.ACCENT_RGB)
        }
        val iconX = x + (COLLAPSED.toInt() - 16) / 2
        ctx.blit(RenderPipelines.GUI_TEXTURED, tabs[i].icon, iconX, ry + (ROW_H - 16) / 2, 0f, 0f, 16, 16, 16, 16,
            if (tabs[i].mono) Theme.TEXT else 0xFFFFFFFF.toInt())
    }

    // search results: every option title that matches
    private fun drawResults(ctx: GuiGraphicsExtractor, left: Int, right: Int, top: Int, mouseX: Int, mouseY: Int): Int {
        val list = hits()
        if (list.isEmpty()) {
            ctx.text(font, Component.literal("Nothing matches \"$query\""), left, top + 2, Theme.HINT, Theme.SHADOW)
            return top + 14
        }
        var y = top
        for ((tabIndex, title) in list) {
            if (mouseX in left..right && mouseY >= y && mouseY < y + 18) {
                ctx.fill(left - 4, y, right + 4, y + 18, (0x18 shl 24) or Theme.INK_RGB)
            }
            ctx.text(font, Component.literal(tabs[tabIndex].name), left, y + 5, Theme.readable(Theme.ACCENT), Theme.SHADOW)
            ctx.text(font, Component.literal(title), left + 60, y + 5, Theme.TEXT, Theme.SHADOW)
            y += 20
        }
        return y
    }

    private fun hits(): List<Pair<Int, String>> =
        tabs.indices.flatMap { i ->
            tabs[i].page.options().filter { it.contains(query, ignoreCase = true) }.map { i to it }
        }

    // input \\
    override fun mouseClicked(click: MouseButtonEvent, doubled: Boolean): Boolean {
        ColorPicker.open?.let { it.popupClick(click.x(), click.y()); return true }
        if (onSearch(click.x(), click.y())) {
            tabs[tab].page.unfocus()
            focused = search
            search.mouseClicked(click, doubled)
            isDragging = true
            return true
        }
        if (focused == search) focused = null

        for (i in tabs.indices) {
            if (rowHit(click.x(), click.y(), i)) {
                if (i != tab) playClick()
                selectTab(i)
                if (query.isNotEmpty()) search.value = ""
                return true
            }
        }

        val inPage = contentScroll.isOver(click.x(), click.y(), panelX() + sidebar.toInt(), panelX() + panelW())
        if (inPage && query.isNotEmpty()) {
            val i = ((click.y() - resultsTop) / 20).toInt()
            val list = hits()
            if (click.y() >= resultsTop && i < list.size) {
                selectTab(list[i].first)
                search.value = ""
                focused = null
                playClick()
                return true
            }
        }
        if (inPage && query.isEmpty() && tabs[tab].page.click(click.x(), click.y())) return true
        if (!inPage) tabs[tab].page.unfocus()
        return super.mouseClicked(click, doubled)
    }

    override fun mouseDragged(click: MouseButtonEvent, dx: Double, dy: Double): Boolean {
        ColorPicker.open?.let { it.popupDrag(click.x(), click.y()); return true }
        return query.isEmpty() && tabs[tab].page.drag(click, dx, dy) || super.mouseDragged(click, dx, dy)
    }

    override fun mouseReleased(click: MouseButtonEvent): Boolean {
        ColorPicker.open?.release()
        return super.mouseReleased(click)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (ColorPicker.open != null) return true
        if (tabScroll.isOver(mouseX, mouseY, panelX(), panelX() + sidebar.toInt())) {
            tabScroll.scroll(scrollY)
            return true
        }
        if (contentScroll.isOver(mouseX, mouseY, panelX() + sidebar.toInt(), panelX() + panelW())) {
            contentScroll.scroll(scrollY)
            return true
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        val page = tabs[tab].page
        if (query.isEmpty() && page.keyPressed(event)) return true
        // the inventory key closes the screen, unless you're typing
        if (minecraft.options.keyInventory.matches(event) && !search.isFocused && !page.typing()) {
            onClose()
            return true
        }
        return super.keyPressed(event)
    }

    override fun charTyped(event: CharacterEvent): Boolean =
        query.isEmpty() && tabs[tab].page.charTyped(event) || super.charTyped(event)

    override fun onFilesDrop(paths: List<Path>) {
        val file = paths.firstOrNull { it.fileName.toString().endsWith(".json", ignoreCase = true) }
        if (file == null) ImportFlow.say("Drop a Shifted .json file to import it", false)
        else ImportFlow.fromFile(file)
    }

    private fun selectTab(i: Int) {
        tabs[tab].page.unfocus()
        tab = i
        ConfManager.config.general.lastTab = i
        contentScroll.target = 0f
        contentScroll.offset = 0f
    }

    private fun playClick() = minecraft.soundManager.play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.6f))

    private fun fit(text: String, max: Int): String {
        if (max <= 0) return ""
        if (font.width(text) <= max) return text
        return font.plainSubstrByWidth(text, max - font.width("…")) + "…"
    }

    private fun roundRect(ctx: GuiGraphicsExtractor, x: Int, y: Int, x2: Int, y2: Int, r: Int, color: Int) {
        ctx.fill(x, y + r, x2, y2 - r, color)
        for (i in 0 until r) {
            val dy = r - i - 0.5
            val inset = (r - sqrt(r * r - dy * dy)).roundToInt()
            ctx.fill(x + inset, y + i, x2 - inset, y + i + 1, color)
            ctx.fill(x + inset, y2 - i - 1, x2 - inset, y2 - i, color)
        }
    }
}
