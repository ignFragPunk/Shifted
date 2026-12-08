package com.frag.shifted.client.config

class AccountData {
    var ubikLastPlayed = 0L
    var ubikReminded = false
    var slayerSessions = mutableMapOf<String, SlayerSession>()
    var lastOnline = 0L
}

class SlayerSession {
    var kills = 0
    var startKnown = false
    var activeMs = 0L
    var killMs = 0L
    var lastKill = 0L
    var cycles = ArrayList<Long>()
}