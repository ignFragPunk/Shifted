package com.frag.shifted.client.features.visual

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Sidebar
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import net.minecraft.world.item.ItemStack
import java.util.Optional

// shows your renamed item names in tooltips + the hotbar and drop
object ItemRenamer {


    private val CODE = Regex("§([0-9a-fk-or])", RegexOption.IGNORE_CASE)
    private val STARS = Regex("[✪➊➋➌➍➎]")
    private val OWN_LINE = Regex("""^\s*(?:(?:[A-Z]+ )*DROP!\s|You summoned your |You despawned your |Autopet equipped your )""")
    private val PET_LEVEL = Regex("""^\[Lvl \d+]\s*""")
    private val TIER = Regex("""\s+[IVX]+$""")

    private val renames get() = ConfManager.config.items.renames
    private val colors get() = ConfManager.config.items.colors

    fun register() {
        ItemTooltipCallback.EVENT.register { _, _, _, lines ->
            if (lines.isNotEmpty()) lines[0] = rename(lines[0])
        }
    }

    // lines only from hypixel
    fun renameDropLine(message: Component): Component =
        if (OWN_LINE.containsMatchIn(message.string.replace(Sidebar.COLOR, ""))) rename(message) else message

    // swaps every renamed name in the text
    fun rename(text: Component): Component {
        if (renames.isEmpty()) return text
        val pieces = mutableListOf<Pair<Style, String>>()
        text.visit<Unit>({ style, s ->
            if (s.isNotEmpty()) pieces.add(style to s)
            Optional.empty()
        }, Style.EMPTY)
        val flat = pieces.joinToString("") { it.second }
        val hits = findHits(flat)
        if (hits.isEmpty()) return text
        return rebuild(pieces, flat, hits)
    }

    // start, end and which name
    private fun findHits(flat: String): List<Triple<Int, Int, String>> {
        val hits = mutableListOf<Triple<Int, Int, String>>()
        var from = 0
        while (true) {
            val (at, key) = next(flat, from) ?: break
            hits.add(Triple(at, at + key.length, key))
            from = at + key.length
        }
        return hits
    }

    private fun next(s: String, from: Int): Pair<Int, String>? =
        renames.keys.filter { it.isNotBlank() }
            .mapNotNull { k -> s.indexOf(k, from, ignoreCase = true).takeIf { it >= 0 }?.let { it to k } }
            .minWithOrNull(compareBy<Pair<Int, String>> { it.first }.thenByDescending { it.second.length })

    // walks the styled pieces again
    private fun rebuild(pieces: List<Pair<Style, String>>, flat: String, hits: List<Triple<Int, Int, String>>): Component {
        val out = Component.empty()
        var pos = 0
        var h = 0
        for ((style, s) in pieces) {
            val end = pos + s.length
            var i = pos
            while (i < end) {
                val hit = hits.getOrNull(h)
                if (hit == null || hit.first >= end) {
                    chunk(out, flat.substring(i, end), flat.substring(pos, i), style) // nothing to rename here
                    break
                }
                if (i < hit.first) {
                    chunk(out, flat.substring(i, hit.first), flat.substring(pos, i), style)
                    i = hit.first
                }
                if (i == hit.first) {
                    val shown = renames.getValue(hit.third)
                    val rgb = colors[hit.third]
                    if (rgb != null) out.append(Component.literal(shown).setStyle(style.withColor(rgb)))
                    else chunk(out, shown, flat.substring(pos, i), style)
                }
                i = minOf(hit.second, end) // skip the old name
                if (hit.second <= end) h++
            }
            pos = end
        }
        return out
    }

    // one piece of text with the colors that were active before it
    private fun chunk(out: MutableComponent, text: String, before: String, style: Style) {
        if (text.isNotEmpty()) out.append(Component.literal(legacy(before) + text).setStyle(style))
    }

    // the color/format codes still active at the end of s
    private fun legacy(s: String): String {
        var state = ""
        for (m in CODE.findAll(s)) {
            val c = m.groupValues[1].lowercase()
            state = when {
                c == "r" -> ""
                c[0] in "0123456789abcdef" -> "§$c"
                else -> state + "§$c"
            }
        }
        return state
    }

    // an item's name without colors, stars, pet level, tier or reforge
    fun baseName(stack: ItemStack): String {
        if (stack.isEmpty) return ""
        var name = stack.hoverName.string.replace(Sidebar.COLOR, "").replace(STARS, "").trim()
        name = PET_LEVEL.replace(name, "") // pet name only
        name = TIER.replace(name, "")
        name = name.trimStart { !it.isLetterOrDigit() }
        val reforge = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.getStringOr("modifier", "") ?: ""
        if (reforge.isNotEmpty()) {
            val word = reforge.replace('_', ' ')
            name = if (name.startsWith(word, ignoreCase = true)) name.substring(word.length).trim()
            else name.substringAfter(' ', name) // drop reforge if at the first text
        }
        return name
    }
}
