package org.nucleon.core.integration

import kotlinx.coroutines.future.await
import net.luckperms.api.LuckPerms
import net.luckperms.api.node.NodeType
import net.luckperms.api.node.types.InheritanceNode
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.nucleon.api.integration.PermissionService

/** [PermissionService] поверх LuckPerms (урезанный набор). */
internal class LuckPermsPermissionService(private val luckPerms: LuckPerms) : PermissionService {

    private val userManager get() = luckPerms.userManager

    override fun has(player: Player, permission: String): Boolean {
        val user = userManager.getUser(player.uniqueId) ?: return player.hasPermission(permission)
        return user.cachedData.permissionData.checkPermission(permission).asBoolean()
    }

    override fun primaryGroup(player: Player): String =
        userManager.getUser(player.uniqueId)?.primaryGroup ?: "default"

    override fun groups(player: Player): Set<String> {
        val user = userManager.getUser(player.uniqueId) ?: return emptySet()
        return user.getNodes(NodeType.INHERITANCE).map { it.groupName }.toSet()
    }

    override fun prefix(player: Player): String? =
        userManager.getUser(player.uniqueId)?.cachedData?.metaData?.prefix

    override fun suffix(player: Player): String? =
        userManager.getUser(player.uniqueId)?.cachedData?.metaData?.suffix

    override suspend fun addGroup(player: OfflinePlayer, group: String) {
        userManager.modifyUser(player.uniqueId) { user ->
            user.data().add(InheritanceNode.builder(group).build())
        }.await()
    }

    override suspend fun removeGroup(player: OfflinePlayer, group: String) {
        userManager.modifyUser(player.uniqueId) { user ->
            user.data().remove(InheritanceNode.builder(group).build())
        }.await()
    }
}
