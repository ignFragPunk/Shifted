package com.frag.shifted.client.config

import net.minecraft.util.StringUtil

// Gson writes the fields in this order
class Conf {

    companion object {
        const val CURRENT_VERSION = 1

        // defaults \\
        // also what a wrong value falls back to
        private const val UBIK_X = 0.02f
        private const val UBIK_Y = 0.30f
        private const val SLAYERS_X = 0.02f
        private const val SLAYERS_Y = 0.40f
        private const val SPAWN_MSG = "{coords} - {boss} spawned"
        private const val MANIA_MSG = "Mania {n}"
        private const val PHASE_MSG = "Phase skip failed"
        private const val LOOT_MSG = "Lootshare on {owner}'s boss secured"
    }

    // choices \\
    enum class UbikMode { OFF, ONCE, REPEAT }
    enum class LockMode { OFF, VAMPIRE, ALL }
    enum class Channel { OFF, PARTY }

    // sections \\
    var configVer = CURRENT_VERSION
    var general = General()
    var ubik = Ubik()
    var visual = Visual()
    var slayers = Slayers()
    var items = Items()
    var loot = Loot()
    var bosses = Bosses()
    var broadcast = Broadcasts()
    var crux = Crux()

    class General {
        var lastTab = 0
        var accent: Int? = null
        var background: Int? = null
        var hudOpacity = 100 // percent 100 = default look
        var updateCheck = true
    }

    class Ubik {
        var hud = true
        var hudScale = 1f
        var hudX = UBIK_X
        var hudY = UBIK_Y
        var mode = UbikMode.OFF
        var repeatMin = 30
    }

    class Visual {
        var noNausea = false
        var skillNums = false
    }

    class Slayers {
        var hud = true
        var hudScale = 1f
        var hudX = SLAYERS_X
        var hudY = SLAYERS_Y
        var spawnAlert = true
        var lockMode = LockMode.OFF
        var svenHighlight = true
        var svenTracer = true
        var clickOrder = false // fixes the f***ing vanilla bug where a click + hotbar switch on the same tick uses the click on the switched slot
                               // died to ts 100 times ty mojang
    }

    class Items {
        var renames = mutableMapOf<String, String>()
        var colors = mutableMapOf<String, Int>()
    }

    class Loot {
        var dropChance = true
    }

    class Spot(var x: Float = 0.5f, var y: Float = 0.5f, var scale: Float = 1f)

    class Bosses {
        var hud = true
        var hidden = mutableSetOf("IMPEL", "CLOTTING") // mechanics here starts as hidden
        var spots = mutableMapOf<String, Spot>()
        var colors = mutableMapOf<String, Int>()
        var maniaLastRing = false
        var ichorPredict = 0 // 0 = off, else how many seconds ahead (5 or 10)
        var clotBox = false
        var springBox = false // box where spring towers will land
        var tracers = mutableSetOf<String>()
        var maniaHelper = false // highlight mania safe blocks
        var impelWarn = false // warn to right click when an entity blocks a click impel
        var aggroAlert = false
        var aggroAdopt = false
        var aggroWarn = true
        var aggroLoot = true
    }

    class Broadcasts {
        var on = false
        var spawn = Channel.OFF
        var mania = Channel.OFF
        var phase = Channel.OFF
        var loot = Channel.OFF
        var spawnMsg = SPAWN_MSG
        var maniaMsg = MANIA_MSG
        var phaseMsg = PHASE_MSG
        var lootMsg = LOOT_MSG
    }

    class Crux {
        var on = false
        var scribe = true
        var scribeT = true
        var frozille = true
    }

    // safe ranges \\
    fun locker() {
        ubik.hudX = pos(ubik.hudX, UBIK_X)
        ubik.hudY = pos(ubik.hudY, UBIK_Y)
        ubik.repeatMin = ubik.repeatMin.coerceIn(1, 120)
        ubik.mode = UbikMode.entries.firstOrNull { it == ubik.mode } ?: UbikMode.OFF
        ubik.hudScale = size(ubik.hudScale)

        slayers.hudX = pos(slayers.hudX, SLAYERS_X)
        slayers.hudY = pos(slayers.hudY, SLAYERS_Y)
        slayers.hudScale = size(slayers.hudScale)
        slayers.lockMode = LockMode.entries.firstOrNull { it == slayers.lockMode } ?: LockMode.OFF

        broadcast.spawn = Channel.entries.firstOrNull { it == broadcast.spawn } ?: Channel.OFF
        broadcast.mania = Channel.entries.firstOrNull { it == broadcast.mania } ?: Channel.OFF
        broadcast.phase = Channel.entries.firstOrNull { it == broadcast.phase } ?: Channel.OFF
        broadcast.loot = Channel.entries.firstOrNull { it == broadcast.loot } ?: Channel.OFF

        broadcast.spawnMsg = chatSafe(broadcast.spawnMsg, SPAWN_MSG)
        broadcast.maniaMsg = chatSafe(broadcast.maniaMsg, MANIA_MSG)
        broadcast.phaseMsg = chatSafe(broadcast.phaseMsg, PHASE_MSG)
        broadcast.lootMsg = chatSafe(broadcast.lootMsg, LOOT_MSG)

        @Suppress("SENSELESS_COMPARISON")
        bosses.spots.entries.removeIf { it.value == null }
        @Suppress("SENSELESS_COMPARISON")
        bosses.colors.entries.removeIf { it.value == null }
        for (s in bosses.spots.values) {
            s.scale = size(s.scale)
            s.x = pos(s.x, 0.5f)
            s.y = pos(s.y, 0.5f)
        }
        bosses.colors.replaceAll { _, c -> c and 0xFFFFFF }

        general.accent = general.accent?.let { it and 0xFFFFFF }
        general.background = general.background?.let { it and 0xFFFFFF }
        general.hudOpacity = general.hudOpacity.coerceIn(0, 100)
    }

    private fun pos(v: Float, def: Float) = if (v.isNaN()) def else v.coerceIn(0f, 1f)
    private fun size(v: Float) = if (v.isNaN()) 1f else v.coerceIn(0.5f, 3f)
    private fun chatSafe(s: String, def: String) = StringUtil.filterText(s).trim().take(100).ifEmpty { def }
}
