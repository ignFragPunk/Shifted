package com.frag.shifted.client.features.visual

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.utils.Chat
import com.frag.shifted.client.utils.Location
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel

// outlines party members
object PartyHighlight {
    const val BLUE = 0x3F8CFF
    private const val KICK_MS = 300_000L // hypixel removes you from the party if you remain offline for 5 mins
    private val RANK = Regex("""\[[^]]+] """)
    private val NAME = Regex("""\w+""")
    private val JOINED = Regex("""^(\w+) joined the party\.""")
    private val LEFT = Regex("""^(?:The party was transferred to \w+ because )?(\w+) (?:left$|has left the party|has been removed from the party|was removed from your party)""")
    private val TALKED = Regex("""^Party > (\w+)[^:]*:""")
    private val ENDED = Regex("""^(?:You left the party|You are not (?:currently )?in a party|You have been kicked from the party|The party was disbanded|\w+ has disbanded the party)""")
    private val LISTS = listOf("You'll be partying with: ", "Party Leader: ", "Party Moderators: ", "Party Members: ")

    private val members = HashSet<String>()
    private var leftAt = 0L
    private val cfg get() = ConfManager.config.visual
    val color get() = cfg.partyColor ?: BLUE

    fun register() {
        Chat.onMessage { read(it.replace(RANK, "")) }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> if (leftAt == 0L) leftAt = System.currentTimeMillis() }
        ClientPlayConnectionEvents.JOIN.register { _, _, _ -> if (Location.onHypixel()) back() }
    }

    private fun back() {
        if (leftAt != 0L && System.currentTimeMillis() - leftAt > KICK_MS) members.clear()
        leftAt = 0L
    }

    private fun read(line: String) {
        LISTS.firstOrNull { line.startsWith(it) }?.let { start ->
            members += NAME.findAll(line.removePrefix(start)).map { it.value }
            return
        }
        when {
            line.startsWith("Party Members (") || ENDED.containsMatchIn(line) -> members.clear()
            line.startsWith("You have joined ") && line.endsWith(" party!") -> {
                members.clear()
                members += line.removePrefix("You have joined ").substringBeforeLast("'")
            }
        }
        (JOINED.find(line) ?: TALKED.find(line))?.let { members += it.groupValues[1] }
        LEFT.find(line)?.let { members -= it.groupValues[1] }
    }

    fun ids(lvl: ClientLevel): List<Int> {
        if (!cfg.partyHighlight) return emptyList()
        val me = Minecraft.getInstance().player
        return lvl.players().filter { it !== me && !it.isInvisible && it.gameProfile.name() in members }.map { it.id }
    }
}