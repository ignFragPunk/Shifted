package com.frag.shifted.client.config

import net.minecraft.util.StringUtil

// fields get saved in this order
class Conf {
    companion object {
        const val CURRENT_VERSION = 1

        // defaults \\
        // also what a wrong value falls back to
        private const val UBIK_X = 0.02f
        private const val UBIK_Y = 0.30f
        private const val SLAYERS_X = 0.02f
        private const val SLAYERS_Y = 0.40f
        private const val ODDS_X = 0.02f
        private const val ODDS_Y = 0.50f
        private const val PERF_X = 0.02f
        private const val PERF_Y = 0.60f
        private const val EFFIGY_X = 0.02f
        private const val EFFIGY_Y = 0.65f
        private const val QUEST_X = 0.02f
        private const val QUEST_Y = 0.75f
        internal const val SPAWN_MSG = "{coords} - {boss} spawned"
        internal const val MANIA_MSG = "Mania {n}"
        internal const val PHASE_MSG = "Phase skip failed"
        internal const val LOOT_MSG = "Lootshare on {owner}'s boss secured"
        internal const val TIME_MSG = "{boss} killed in {time}"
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
    var skip = PhaseSkip()
    var broadcast = Broadcasts()
    var crux = Crux()
    var rift = Rift()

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
        var mode = UbikMode.REPEAT
        var repeatMin = 30
    }

    class Visual {
        var noNausea = true
        var skillNums = false
        var skipFront = false // no front view on f5
        var partyHighlight = false // outline party members
        var partyColor: Int? = null
        var stashLine = false // stash message in 1 line
        var stashEvery = 1 // minutes
        var perfHud = false // fps, tps and ping
        var perfScale = 1f
        var perfX = PERF_X
        var perfY = PERF_Y
    }

    class Slayers {
        var hud = true
        var hudScale = 1f
        var hudX = SLAYERS_X
        var hudY = SLAYERS_Y
        var spawnAlert = true
        var killTime = true
        var questXp = false // vampire quest xp
        var questBoard = false // in the scoreboard, else on hud
        var questScale = 1f
        var questX = QUEST_X
        var questY = QUEST_Y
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
        var odds = false
        var oddsScale = 1f
        var oddsX = ODDS_X
        var oddsY = ODDS_Y
        var picks = mutableSetOf<String>() // item ids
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
        var tracers = mutableSetOf("ICHOR", "KILLER SPRING", "CLOTGOYLES")
        var maniaHelper = true // highlight mania safe blocks
        var impelWarn = true // warn to right click when an entity blocks a click impel
        var impelClick = false // left click waits 1 tick if you just turned for a click impel
        var bossHitbox = false // boss hitbox
        var hitboxFull = false // fills the hitbox
        var mobHighlight = false // outline thralls, splatters and fledglings
        var stakeAlert = true
        var stakeHl = true // boss outline
        var stakeSlot = true
        var stakeCh = true // steak as crosshair
        var stakeText = true
        var aggroAlert = true
        var aggroAdopt = true
        var aggroWarn = true
        var aggroLoot = true
    }

    class PhaseSkip {
        var on = false
        var crosshair = true
        var hideClots = true
        var clotOpacity = 0 // percent, 0 = fully hidden
        var clotHitbox = false // only when you aim
        var line = false
        var colors = mutableMapOf<String, Int>()
    }

    class Broadcasts {
        var on = false
        var spawn = Channel.PARTY
        var mania = Channel.PARTY
        var phase = Channel.PARTY
        var loot = Channel.PARTY
        var time = Channel.OFF
        var spawnMsg = SPAWN_MSG
        var maniaMsg = MANIA_MSG
        var phaseMsg = PHASE_MSG
        var lootMsg = LOOT_MSG
        var timeMsg = TIME_MSG
    }

    class Crux {
        var on = true
        var scribe = true
        var scribeT = true
        var scribeSkip = true
        var frozille = true
    }

    class Rift {
        var tpBox = false // outline the blocks you aim at with your aotl
        var effigies = true
        var effigyBox = true // outline
        var effigyHud = true
        var effigyScale = 1f
        var effigyX = EFFIGY_X
        var effigyY = EFFIGY_Y
    }

    // turn every feature off
    fun allOff() {
        ubik.mode = UbikMode.OFF
        visual.noNausea = false
        visual.skillNums = false
        visual.skipFront = false
        visual.partyHighlight = false
        visual.stashLine = false
        visual.perfHud = false
        slayers.hud = false
        slayers.spawnAlert = false
        slayers.killTime = false
        slayers.questXp = false
        slayers.lockMode = LockMode.OFF
        slayers.svenHighlight = false
        slayers.svenTracer = false
        slayers.clickOrder = false
        loot.dropChance = false
        loot.odds = false
        bosses.hud = false
        bosses.maniaLastRing = false
        bosses.maniaHelper = false
        bosses.impelWarn = false
        bosses.impelClick = false
        bosses.bossHitbox = false
        bosses.mobHighlight = false
        bosses.stakeAlert = false
        bosses.aggroAlert = false
        bosses.aggroAdopt = false
        skip.on = false
        broadcast.on = false
        crux.on = false
        rift.tpBox = false
        rift.effigies = false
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
        slayers.questX = pos(slayers.questX, QUEST_X)
        slayers.questY = pos(slayers.questY, QUEST_Y)
        slayers.questScale = size(slayers.questScale)
        slayers.lockMode = LockMode.entries.firstOrNull { it == slayers.lockMode } ?: LockMode.OFF

        loot.oddsX = pos(loot.oddsX, ODDS_X)
        loot.oddsY = pos(loot.oddsY, ODDS_Y)
        loot.oddsScale = size(loot.oddsScale)

        visual.perfX = pos(visual.perfX, PERF_X)
        visual.perfY = pos(visual.perfY, PERF_Y)
        visual.perfScale = size(visual.perfScale)
        visual.stashEvery = visual.stashEvery.coerceIn(1, 30)

        rift.effigyX = pos(rift.effigyX, EFFIGY_X)
        rift.effigyY = pos(rift.effigyY, EFFIGY_Y)
        rift.effigyScale = size(rift.effigyScale)

        broadcast.spawn = Channel.entries.firstOrNull { it == broadcast.spawn } ?: Channel.OFF
        broadcast.mania = Channel.entries.firstOrNull { it == broadcast.mania } ?: Channel.OFF
        broadcast.phase = Channel.entries.firstOrNull { it == broadcast.phase } ?: Channel.OFF
        broadcast.loot = Channel.entries.firstOrNull { it == broadcast.loot } ?: Channel.OFF
        broadcast.time = Channel.entries.firstOrNull { it == broadcast.time } ?: Channel.OFF

        broadcast.spawnMsg = chat(broadcast.spawnMsg, SPAWN_MSG)
        broadcast.maniaMsg = chat(broadcast.maniaMsg, MANIA_MSG)
        broadcast.phaseMsg = chat(broadcast.phaseMsg, PHASE_MSG)
        broadcast.lootMsg = chat(broadcast.lootMsg, LOOT_MSG)
        broadcast.timeMsg = chat(broadcast.timeMsg, TIME_MSG)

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
        skip.clotOpacity = skip.clotOpacity.coerceIn(0, 100)
        skip.colors.replaceAll { _, c -> c and 0xFFFFFF }

        general.accent = general.accent?.let { it and 0xFFFFFF }
        general.background = general.background?.let { it and 0xFFFFFF }
        visual.partyColor = visual.partyColor?.let { it and 0xFFFFFF }
        general.hudOpacity = general.hudOpacity.coerceIn(0, 100)
    }

    private fun pos(v: Float, def: Float) = if (v.isNaN()) def else v.coerceIn(0f, 1f)
    private fun size(v: Float) = if (v.isNaN()) 1f else v.coerceIn(0.5f, 3f)
    private fun chat(s: String, def: String) = StringUtil.filterText(s).trim().take(100).ifEmpty { def }
}
