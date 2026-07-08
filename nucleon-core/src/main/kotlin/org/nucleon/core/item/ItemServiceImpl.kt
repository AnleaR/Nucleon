package org.nucleon.core.item

import com.destroystokyo.paper.profile.ProfileProperty
import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import org.nucleon.api.integration.HeadService
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.inventory.meta.PotionMeta
import org.bukkit.inventory.meta.SkullMeta
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin
import org.bukkit.potion.PotionEffect
import org.bukkit.potion.PotionEffectType
import org.nucleon.api.item.ItemConfig
import org.nucleon.api.item.ItemService
import java.util.UUID

/**
 * Реализация [ItemService] на актуальном API Paper 26.2.
 *
 * Имя/лор — MiniMessage с выключенным по умолчанию курсивом; чары и эффекты
 * зелья резолвятся через реестры; блеск — через `enchantmentGlintOverride`;
 * PDC-данные кладутся под ключами плагина Nucleon.
 */
internal class ItemServiceImpl(private val plugin: Plugin) : ItemService {

    private val miniMessage = MiniMessage.miniMessage()
    private val logger = plugin.logger
    private val enchantmentRegistry = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)
    private val effectRegistry = RegistryAccess.registryAccess().getRegistry(RegistryKey.MOB_EFFECT)

    override fun build(config: ItemConfig): ItemStack {
        val base = hdbBase(config) ?: ItemStack.of(resolveMaterial(config), config.amount.coerceAtLeast(1))
        base.editMeta { meta -> applyMeta(meta, config) }
        return base
    }

    /**
     * База для `hdb-<id>`: берёт голову из [HeadService], если HeadDatabase
     * установлен. `null`, если материал не hdb-* или интеграции нет.
     */
    private fun hdbBase(config: ItemConfig): ItemStack? {
        if (!config.material.startsWith("hdb-", ignoreCase = true)) return null
        val heads = plugin.server.servicesManager.load(HeadService::class.java) ?: return null
        val head = heads.head(config.material.substring(4)) ?: return null
        head.amount = config.amount.coerceAtLeast(1)
        return head
    }

    /** Материал: голова при текстуре, иначе по имени; hdb-* без HDB → PLAYER_HEAD. */
    private fun resolveMaterial(config: ItemConfig): Material {
        if (config.headTexture != null) return Material.PLAYER_HEAD
        val raw = config.material
        if (raw.startsWith("hdb-", ignoreCase = true)) {
            logger.warning("Материал '$raw': HeadDatabase не установлен, ставлю PLAYER_HEAD")
            return Material.PLAYER_HEAD
        }
        return Material.matchMaterial(raw) ?: run {
            logger.warning("Неизвестный материал '$raw', подставляю BARRIER (видно в игре)")
            Material.BARRIER
        }
    }

    private fun applyMeta(meta: ItemMeta, config: ItemConfig) {
        config.name?.let { meta.displayName(render(it)) }
        if (config.lore.isNotEmpty()) {
            meta.lore(config.lore.map { render(it) })
        }
        config.model?.let { key -> NamespacedKey.fromString(key)?.let(meta::setItemModel) }

        for ((name, level) in config.enchants) {
            enchantment(name)?.let { meta.addEnchant(it, level, true) }
                ?: logger.warning("Неизвестные чары '$name' — пропускаю")
        }
        for (flagName in config.flags) {
            runCatching { ItemFlag.valueOf(flagName) }.getOrNull()?.let { meta.addItemFlags(it) }
                ?: logger.warning("Неизвестный флаг предмета '$flagName' — пропускаю")
        }
        if (config.glow) meta.setEnchantmentGlintOverride(true)

        if (config.potions.isNotEmpty() && meta is PotionMeta) {
            for (spec in config.potions) {
                effect(spec.type)?.let {
                    meta.addCustomEffect(PotionEffect(it, spec.duration, spec.amplifier), true)
                }
            }
        }
        if (config.data.isNotEmpty()) {
            val container = meta.persistentDataContainer
            for ((key, value) in config.data) {
                container.set(NamespacedKey(plugin, key), PersistentDataType.STRING, value)
            }
        }
        if (config.headTexture != null && meta is SkullMeta) {
            val profile = Bukkit.createProfile(UUID.randomUUID())
            profile.setProperty(ProfileProperty("textures", config.headTexture!!))
            meta.playerProfile = profile
        }
    }

    /** MiniMessage → Component, курсив выключен, если явно не задан. */
    private fun render(mini: String): Component =
        miniMessage.deserialize(mini).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE)

    private fun enchantment(name: String): Enchantment? = enchantmentRegistry.get(keyOf(name))

    private fun effect(name: String): PotionEffectType? = effectRegistry.get(keyOf(name))

    /** `sharpness` → minecraft:sharpness; `ns:key` → как есть; всё в нижнем регистре. */
    private fun keyOf(name: String): NamespacedKey {
        val lower = name.lowercase()
        return if (lower.contains(':')) {
            NamespacedKey.fromString(lower) ?: NamespacedKey.minecraft(lower.substringAfter(':'))
        } else {
            NamespacedKey.minecraft(lower)
        }
    }
}
