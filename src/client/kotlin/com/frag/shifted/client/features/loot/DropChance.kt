package com.frag.shifted.client.features.loot

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Sidebar
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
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

    private const val SHARE_CUT = 0.2 // 1/5 chance for loot share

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
        val color = colorOf(original, name)
        name = DropData.book(name)
        val mf = m.groupValues[2].replace(",", "").toDoubleOrNull() ?: 0.0

        var items = DropData.find(name)
        if (items.isEmpty()) return shown
        items.filter { it.color == color }.let { if (it.isNotEmpty()) items = it }

        var sources = items.flatMap { DropSource.of(it) }
        sources.filter { it.count == count }.let { if (it.isNotEmpty() && count > 1) sources = it }
        val slayer = m.groupValues[1].trim().startsWith("(")
        val share = if (slayer) LootShare.slayer(name, color, count) else LootShare.diana(sources)
        val chances = sources.map { it.chance }.distinct()
        if (chances.isEmpty() || chances.min() >= 100.0) return shown
        val cut = if (share == LootShare.Share.SHARED) SHARE_CUT else 1.0
        return shown.copy().append(suffix(chances.min() * cut, chances.max() * cut, mf, sources, cut, share))
    }

    private fun suffix(lo: Double, hi: Double, mf: Double, sources: List<DropData.Source>, cut: Double, share: LootShare.Share): Component {
        val out = Component.literal(" ").withStyle(ChatFormatting.DARK_GRAY)
        if (lo == hi) {
            out.append(Component.literal(oneIn(lo)).withStyle(ChatFormatting.WHITE))
            if (mf > 0) {
                val eff = (lo * (1 + mf / 100)).coerceAtMost(100.0) // hypixel: chance × (1 + MF / 100)
                out.append(Component.literal(" → ").withStyle(ChatFormatting.DARK_GRAY))
                out.append(Component.literal(oneIn(eff)).withStyle(ChatFormatting.GREEN))
            }
        } else {
            val list = sources.sortedBy { it.chance }
            val mult = if (mf > 0) 1 + mf / 100 else 1.0
            val text = list.take(3).joinToString(" · ") {
                val base = it.chance * cut
                if (mf > 0) "${it.mob} ${oneIn(base)} → ${oneIn((base * mult).coerceAtMost(100.0))}"
                else "${it.mob} ${oneIn(base)}"
            }
            out.append(Component.literal(text).withStyle(ChatFormatting.WHITE))
            if (list.size > 3) out.append(Component.literal(" · +${list.size - 3} more").withStyle(ChatFormatting.GRAY))
        }
        sources.firstNotNullOfOrNull { it.note }?.let { out.append(Component.literal(" $it").withStyle(ChatFormatting.GRAY)) }
        if (cut < 1.0) out.append(Component.literal(" (loot share)").withStyle(ChatFormatting.GRAY))
        if (share == LootShare.Share.EITHER) {
            val ls = if (lo == hi) " ${oneIn(lo * SHARE_CUT)}" else ""
            out.append(Component.literal(" (or loot share$ls)").withStyle(ChatFormatting.GRAY))
        }
        return out
    }

    // the item name's color code
    private fun colorOf(line: Component, name: String): String {
        var code = ""
        line.visit<Unit>({ style, piece ->
            if (code.isEmpty() && piece.contains(name)) {
                code = code(style)
                if (code.isEmpty()) LAST_COLOR.find(piece.substringBefore(name))?.let { code = it.groupValues[1] }
            }
            Optional.empty()
        }, Style.EMPTY)
        return code
    }

    fun code(style: Style): String {
        val i = style.color?.value?.let { CHAT_RGB.indexOf(it) } ?: -1
        return if (i >= 0) i.toString(16) else ""
    }

    private fun oneIn(v: Double) = "1 in " + String.format(Locale.ROOT, "%,d", (100.0 / v).roundToLong())
}
