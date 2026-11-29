package com.frag.shifted.client.features.loot

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Sidebar
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import java.math.BigDecimal
import java.math.MathContext
import java.util.Locale
import java.util.Optional
import kotlin.math.roundToLong

// adds the drop chance to drop lines
object DropChance {

    // text \\
    private val DROP = Regex("""^\s*(?:[A-Z]+ )*DROP!\s+(.+?)(?:\s+\(\+([\d,.]+)%?\s*\S?\s*Magic Find\))?\s*$""")
    private val COUNT = Regex("""^(\d+)x\s+""")
    private val RARITY = Regex("""^(?:COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC)\s+""")
    private val LAST_COLOR = Regex("§([0-9a-f])[^§]*$")

    private val CHAT_RGB = intArrayOf(
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    )

    // original = the line as hypixel sent it, shown = after the rename if there is any
    fun add(original: Component, shown: Component): Component {
        if (!ConfManager.config.loot.dropChance) return shown
        val m = DROP.find(original.string.replace(Sidebar.COLOR, "").trim()) ?: return shown
        var name = m.groupValues[1].trim().removeSurrounding("(", ")").trim()
        val count = COUNT.find(name)?.groupValues?.get(1)?.toInt() ?: 1
        name = name.replace(COUNT, "").replace(RARITY, "")
        val mf = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0

        var items = DropData.find(name)
        if (items.isEmpty()) return shown
        val color = colorOf(original, name)
        items.filter { it.color == color }.let { if (it.isNotEmpty()) items = it }

        var sources = items.flatMap { DropSource.of(it) }
        sources.filter { it.count == count }.let { if (it.isNotEmpty() && count > 1) sources = it }
        val chances = sources.map { it.chance }.distinct()
        if (chances.isEmpty() || chances.min() >= 100.0) return shown
        return shown.copy().append(suffix(chances.min(), chances.max(), mf, sources.firstNotNullOfOrNull { it.note }))
    }

    private fun suffix(lo: Double, hi: Double, mf: Double, note: String?): Component {
        val out = Component.literal(" | ").withStyle(ChatFormatting.DARK_GRAY)
        if (lo == hi) {
            out.append(Component.literal(pct(lo)).withStyle(ChatFormatting.WHITE))
            out.append(Component.literal(" (${oneIn(lo)})").withStyle(ChatFormatting.GRAY))
            if (mf > 0) {
                val eff = (lo * (1 + mf / 100)).coerceAtMost(100.0) // hypixel: chance × (1 + MF / 100)
                out.append(Component.literal(" → ").withStyle(ChatFormatting.DARK_GRAY))
                out.append(Component.literal(pct(eff)).withStyle(ChatFormatting.GREEN))
                out.append(Component.literal(" (${oneIn(eff)})").withStyle(ChatFormatting.GRAY))
            }
        } else {
            out.append(Component.literal("${pct(lo)} – ${pct(hi)}").withStyle(ChatFormatting.WHITE))
            out.append(Component.literal(" (depends on the mob)").withStyle(ChatFormatting.GRAY))
        }
        note?.let { out.append(Component.literal(" $it").withStyle(ChatFormatting.GRAY)) }
        return out
    }

    // the item name's color code
    private fun colorOf(line: Component, name: String): String {
        var code = ""
        line.visit<Unit>({ style, piece ->
            if (code.isEmpty() && piece.contains(name)) {
                val rgb = style.color?.value
                val i = if (rgb == null) -1 else CHAT_RGB.indexOf(rgb)
                code = if (i >= 0) i.toString(16) else ""
                if (code.isEmpty()) LAST_COLOR.find(piece.substringBefore(name))?.let { code = it.groupValues[1] }
            }
            Optional.empty()
        }, Style.EMPTY)
        return code
    }

    private fun pct(v: Double) = BigDecimal(v).round(MathContext(3)).stripTrailingZeros().toPlainString() + "%"

    private fun oneIn(v: Double) = "1 in " + String.format(Locale.ROOT, "%,d", (100.0 / v).roundToLong())
}
