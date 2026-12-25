package com.frag.shifted.client.utils

object Time {
    // 1h 10m / 1m 10s / 10s
    fun short(ms: Long): String {
        val s = (ms + 999) / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return when {
            h > 0 -> "${h}h ${m}m"
            m > 0 -> "${m}m ${sec}s"
            else -> "${sec}s"
        }
    }

    // 61.2s
    fun exact(ms: Long) = "${ms / 100 / 10.0}s"
}