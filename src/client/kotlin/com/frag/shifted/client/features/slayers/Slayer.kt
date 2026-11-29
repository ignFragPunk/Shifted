package com.frag.shifted.client.features.slayers

// track every slayer
enum class Slayer(val display: String, val chatWord: String, val areas: List<String>, vararg val boardNames: String) {
    REVENANT("Revenant", "Zombie", listOf("Graveyard", "Crypts", "Revenant Cave"), "Revenant Horror", "Atoned Horror"),
    TARANTULA("Tarantula", "Spider", listOf("Spider Mound", "Arachne's Burrow", "Arachne's Sanctuary", "Burning Desert"), "Tarantula Broodfather", "Conjoined Brood"),
    SVEN("Sven", "Wolf", listOf("Ruins", "Howling Cave", "Soul Cave", "Spirit Cave", "Restless Cave"), "Sven Packmaster"),
    VOIDGLOOM("Voidgloom", "Enderman", listOf("Void Sepulture", "Zealot Bruiser Hideout", "Dragon's Nest"), "Voidgloom Seraph"),
    INFERNO("Inferno", "Blaze", listOf("Stronghold", "The Wasteland", "Smoldering Tomb"), "Inferno Demonlord"),
    VAMPIRE("Riftstalker Bloodfiend", "Vampire", listOf("Stillgore Château", "Oubliette"), "Bloodfiend");

    companion object {
        fun fromChat(word: String) = entries.firstOrNull { it.chatWord == word }
        fun fromBoard(line: String) = entries.firstOrNull { s -> s.boardNames.any { line.contains(it) } }
    }
}