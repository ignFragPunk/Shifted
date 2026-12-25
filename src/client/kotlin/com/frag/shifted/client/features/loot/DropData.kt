package com.frag.shifted.client.features.loot

import com.frag.shifted.Shifted
import com.frag.shifted.client.utils.Chat
import com.frag.shifted.client.utils.Sidebar
import com.google.gson.Gson

// drop chances from neu, fixed with the wiki
object DropData {
    class Source(val mob: String = "", val chance: Double = 0.0, val count: Int = 1,
                 val note: String? = null, val kind: String? = null)
    class Item(val name: String = "", val color: String = "", val from: List<Source> = emptyList())
    class Drop(val id: String, val name: String, val chance: Double, val item: Item) {
        val rgb get() = Chat.COLORS[item.color.toIntOrNull(16) ?: 15] // hypixel's color for it
    }
    private class Data(val neuCommit: String = "", val items: Map<String, Item> = emptyMap(),
                       val seaCreatures: Map<String, String> = emptyMap())

    private val ROMANS = listOf("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")
    private val BOOK = Regex("""^([A-Z_]+);(\d+)$""")

    private var byName = mapOf<String, List<Item>>()
    private var books = mapOf<String, String>()
    private var byMob = mapOf<String, List<Drop>>() // rare drops only
    private var catchLines = mapOf<String, String>() // sea creature catch line -> its name

    fun load() {
        try {
            val stream = DropData::class.java.getResourceAsStream("/assets/shifted/data/drops.json")
                ?: return Shifted.LOGGER.warn("drops.json is missing from the jar")
            val data = stream.reader(Charsets.UTF_8).use { Gson().fromJson(it, Data::class.java) }
            val map = HashMap<String, MutableList<Item>>()
            val bare = HashMap<String, String>()
            val mobs = HashMap<String, MutableList<Drop>>()
            for ((id, item) in data.items) {
                map.getOrPut(key(item.name)) { mutableListOf() }.add(item)
                for (s in item.from) if (s.chance < 100) {
                    mobs.getOrPut(s.mob.removePrefix("Riftstalker ")) { mutableListOf() }.add(Drop(id, label(id, item), s.chance, item))
                }
                bookName(id, item)?.let {
                    map.getOrPut(key(it)) { mutableListOf() }.add(item)
                    bare[key(it.removePrefix("Enchanted Book (").removeSuffix(")"))] = it
                }
            }
            byName = map
            books = bare
            byMob = mobs.mapValues { (_, d) -> d.sortedBy { it.chance } }
            catchLines = data.seaCreatures
            Shifted.LOGGER.info("Drop chances loaded: {} items (NEU {})", data.items.size, data.neuCommit.take(7))
        } catch (e: Exception) {
            Shifted.LOGGER.warn("Couldn't read drops.json", e)
        }
    }

    // book name like the drop line shows it
    private fun bookName(id: String, item: Item): String? {
        if (item.name != "Enchanted Book") return null
        val book = BOOK.find(id) ?: return null
        val lvl = book.groupValues[2].toInt()
        if (lvl >= ROMANS.size) return null
        val ench = book.groupValues[1].removePrefix("ULTIMATE_").replace('_', ' ').lowercase()
            .split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        return "Enchanted Book ($ench ${ROMANS[lvl]})"
    }

    // short name for menus, bundles all have the same one
    private fun label(id: String, item: Item) = bookName(id, item)?.removeSurrounding("Enchanted Book (", ")")
        ?: when (id) {
            "ENCHANTED_BOOK_BUNDLE_THE_ONE" -> "The One IV"
            "ENCHANTED_BOOK_BUNDLE_QUANTUM" -> "Quantum III"
            else -> item.name
        }

    // rarest first
    fun of(mob: String): List<Drop> = byMob[mob] ?: emptyList()

    fun find(name: String): List<Item> = byName[key(name)] ?: emptyList()

    fun book(name: String) = books[key(name)] ?: name

    fun seaCreature(line: String): String? = catchLines[line.trim()]

    // lower case, no colors, no symbols, single spaces
    fun key(name: String) = name.replace(Sidebar.COLOR, "")
        .trimStart { !it.isLetterOrDigit() && it != '[' && it != '(' }
        .split(' ').filter { it.isNotEmpty() }.joinToString(" ").lowercase()
}
