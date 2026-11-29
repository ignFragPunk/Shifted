package com.frag.shifted.client.features.visual

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Sidebar
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import java.util.Optional

object SkillNumbers {

    private const val KEY = "SKILL LEVEL UP"
    private val OWN = Regex("""^\s*SKILL LEVEL UP """, RegexOption.MULTILINE) // only from hypixel
    private val ROMAN = Regex("""(?:(?<=§[0-9a-fk-or])|(?<![A-Za-z0-9§]))[IVXLCDM]+(?![A-Za-z])""")

    // roman numerals \\
    private val VAL = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
    private val SYM = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
    private val DIGIT = mapOf('I' to 1, 'V' to 5, 'X' to 10, 'L' to 50, 'C' to 100, 'D' to 500, 'M' to 1000)

    // converting \\
    fun convert(msg: Component): Component {
        if (!ConfManager.config.visual.skillNums) return msg
        if (!OWN.containsMatchIn(msg.string.replace(Sidebar.COLOR, ""))) return msg
        val pieces = mutableListOf<Pair<Style, String>>()
        msg.visit<Unit>({ style, s ->
            if (s.isNotEmpty()) pieces.add(style to s)
            Optional.empty()
        }, Style.EMPTY)
        val flat = pieces.joinToString("") { it.second }
        val at = flat.indexOf(KEY)
        if (at < 0) return msg
        val from = at + KEY.length
        val to = flat.indexOf('\n', from).let { if (it < 0) flat.length else it } // that line only
        val out = Component.empty()
        var pos = 0
        for ((style, s) in pieces) {
            val a = maxOf(pos, from) - pos
            val b = minOf(pos + s.length, to) - pos
            val text = if (a < b) s.substring(0, a) + numbers(s.substring(a, b)) + s.substring(b) else s
            out.append(Component.literal(text).setStyle(style)) // each piece keeps its colour
            pos += s.length
        }
        return out
    }

    private fun numbers(s: String) = ROMAN.replace(s) { m -> parse(m.value)?.toString() ?: m.value }

    // a roman numeral's value
    private fun parse(r: String): Int? {
        var total = 0
        for (i in r.indices) {
            val a = DIGIT.getValue(r[i])
            val b = if (i + 1 < r.length) DIGIT.getValue(r[i + 1]) else 0
            total += if (a < b) -a else a
        }
        return if (total in 1..3999 && roman(total) == r) total else null
    }

    private fun roman(n0: Int): String {
        var n = n0
        val sb = StringBuilder()
        for (i in VAL.indices) while (n >= VAL[i]) {
            sb.append(SYM[i])
            n -= VAL[i]
        }
        return sb.toString()
    }
}
