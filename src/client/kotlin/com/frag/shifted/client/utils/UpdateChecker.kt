package com.frag.shifted.client.utils

import com.frag.shifted.client.config.ConfManager
import com.frag.shifted.client.gui.Theme
import com.google.gson.JsonParser
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

// checks github releases
object UpdateChecker {

    // constants \\
    private const val API = "https://api.github.com/repos/ignFragPunk/Shifted/releases?per_page=10"
    private const val TIMEOUT_S = 5L

    // state \\
    private var checked = false

    fun register() {
        ClientPlayConnectionEvents.JOIN.register { _, _, _ ->
            if (checked || !ConfManager.config.general.updateCheck) return@register
            checked = true
            Thread(::fetch, "shifted-update").apply { isDaemon = true; start() }
        }
    }

    private fun fetch() {
        val raw = FabricLoader.getInstance().getModContainer("shifted")
            .orElse(null)?.metadata?.version?.friendlyString ?: return
        val cur = raw.substringBefore('+')
        val suffix = raw.substringAfter('+', "").let { if (it.isEmpty()) "" else "+$it" }
        try {
            val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(TIMEOUT_S)).build()
            val req = HttpRequest.newBuilder(URI.create(API))
                .timeout(Duration.ofSeconds(TIMEOUT_S))
                .header("User-Agent", "Shifted")
                .GET().build()
            val res = client.send(req, HttpResponse.BodyHandlers.ofString())
            if (res.statusCode() != 200) return

            var bestVer: String? = null
            var bestUrl: String? = null
            for (el in JsonParser.parseString(res.body()).asJsonArray) {
                val obj = el.asJsonObject
                if (obj.get("draft")?.asBoolean == true || obj.get("prerelease")?.asBoolean == true) continue
                val tag = obj.get("tag_name")?.asString ?: continue
                val jars = obj.getAsJsonArray("assets") ?: continue
                if (jars.none { it.asJsonObject.get("name").asString.endsWith("$suffix.jar") }) continue
                val ver = tag.removePrefix("v").substringBefore('+')
                if (newer(ver, bestVer ?: cur)) {
                    bestVer = ver
                    bestUrl = obj.get("html_url")?.asString
                }
            }
            val ver = bestVer ?: return
            val url = bestUrl ?: return
            Minecraft.getInstance().execute { notify(ver, url) }
        } catch (_: Exception) {
        }
    }

    private fun notify(ver: String, url: String) {
        val link = Component.literal("(click to open)").withStyle { s ->
            s.withColor(Theme.HUD_ACCENT_RGB)
                .withUnderlined(true)
                .withClickEvent(ClickEvent.OpenUrl(URI.create(url)))
                .withHoverEvent(HoverEvent.ShowText(Component.literal(url)))
        }
        val msg = Component.literal("Update available: ")
            .withColor(Theme.HUD_TEXT_RGB)
            .append(Component.literal("v$ver ").withColor(Theme.READY_RGB))
            .append(link)
        Chat.send(msg)
    }

    private fun newer(a: String, b: String): Boolean {
        val pa = a.split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val diff = (pa.getOrElse(i) { 0 }) - (pb.getOrElse(i) { 0 })
            if (diff != 0) return diff > 0
        }
        return false
    }
}