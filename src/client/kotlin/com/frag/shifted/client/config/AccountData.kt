package com.frag.shifted.client.config

class AccountData {
    var ubikLastPlayed = 0L
    var ubikReminded = false
    var slayerSessions = mutableMapOf<String, SlayerSession>()
    var lastOnline = 0L
    var ping = ArrayList<Long>() // click to number delay, kept between restarts
    var rtt = ArrayList<Long>()
    var mf = mutableMapOf<String, Double>()
    var dry = mutableMapOf<String, DryStreak>()
    var worst = mutableMapOf<String, Int>() // most kills one drop took
    var dyeYear = 0L // last year you opened vincent's dyes menu
    var sangria = 1 // its boost that year
    var best = mutableMapOf<String, Long>() // fastest kill of each boss
    var parts = mutableMapOf<String, List<Long>>() // fastest phase skips of each boss
    var quest = Quest()
    var combat = 1.0 // combat xp bonus
    var flat = 0.0
}

// vampire quest
class Quest {
    var target = 0 // 0 = no quest
    var exact = 0 // from the scoreboard
    var gains = ArrayList<Double>() // every +N
    var goals = mutableSetOf<Int>() // the y in x/y Kills
}

class DryStreak {
    var kills = 0
    var dry = 0.0 // 1 = the average wait
}

class SlayerSession {
    var kills = 0
    var startKnown = false
    var activeMs = 0L
    var killMs = 0L
    var lastKill = 0L
    var cycles = ArrayList<Long>()
}