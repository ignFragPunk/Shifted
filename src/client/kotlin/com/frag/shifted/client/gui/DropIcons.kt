package com.frag.shifted.client.gui

import com.google.common.collect.ImmutableMultimap
import com.mojang.authlib.GameProfile
import com.mojang.authlib.properties.Property
import com.mojang.authlib.properties.PropertyMap
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.nbt.TagParser
import net.minecraft.resources.Identifier
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.ResolvableProfile
import java.util.Base64
import java.util.UUID

// pictures of the vampire drops
object DropIcons {
    private const val BOOK = "e5be22b5d4a875d77df3f7710ff4578ef27939a9684cbdb3d31d973f166849"
    private val HEADS = mapOf(
        "ENCHANTED_BOOK_BUNDLE_THE_ONE" to BOOK,
        "ENCHANTED_BOOK_BUNDLE_QUANTUM" to BOOK,
        "DYE_SANGRIA" to "e2fc1b982a6206adb80760a28cbed0a8350062768a04106519093a4de0448629",
        "GUARDIAN_LUCKY_BLOCK" to "46ef21c8575a306999142b0814f163cb403ec0fa51beca81dd074b02dfe266af",
        "SOULTWIST_RUNE;1" to "f5ffdfbd490fc7310d61a1c4c35a4e0cd2f9fccc1239c6a4bcd7dec05e25ea67",
        "UNFANGED_VAMPIRE_PART" to "e1883eb5e47ceeed02063fb8ec0f7584717ac8c79521ae32cf0606ebcf740e70",
    )
    private val icons = HashMap<String, ItemStack>()

    fun of(id: String): ItemStack {
        HEADS[id]?.let { hash -> return icons.getOrPut(id) { head(hash).tag(id) } }
        val stone = "power_stones/${id.lowercase()}"
        val pack = Minecraft.getInstance().resourceManager
            .getResource(Identifier.parse("hypixel_skyblock:items/item/$stone.json")).isPresent // only loaded in skyblock
        return icons.getOrPut("$id $pack") {
            val item = if (pack) ItemStack(Items.PAPER).apply { set(DataComponents.ITEM_MODEL, Identifier.parse("hypixel_skyblock:item/$stone")) }
            else ItemStack(if (id == "CHOCOLATE_CHIP") Items.COOKIE else Items.MAGMA_CREAM)
            item.tag(id)
        }
    }

    // hypixel's item id, texture packs look for it
    private fun ItemStack.tag(id: String) = apply {
        val nbt = if (id == "SOULTWIST_RUNE;1") "{id:RUNE,runes:{SOULTWIST:1}}" else "{id:$id}"
        set(DataComponents.CUSTOM_DATA, CustomData.of(TagParser.parseCompoundFully(nbt)))
    }

    private fun head(hash: String): ItemStack {
        val json = """{"textures":{"SKIN":{"url":"https://textures.minecraft.net/texture/$hash"}}}"""
        val skin = Property("textures", Base64.getEncoder().encodeToString(json.toByteArray()))
        val profile = GameProfile(UUID.nameUUIDFromBytes(hash.toByteArray()), "Shifted", PropertyMap(ImmutableMultimap.of("textures", skin)))
        return ItemStack(Items.PLAYER_HEAD).apply { set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile)) }
    }
}