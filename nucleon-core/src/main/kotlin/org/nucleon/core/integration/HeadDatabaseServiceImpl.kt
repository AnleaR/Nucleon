package org.nucleon.core.integration

import me.arcaniax.hdb.api.HeadDatabaseAPI
import org.bukkit.inventory.ItemStack
import org.nucleon.api.integration.HeadService

/** [HeadService] поверх HeadDatabase API. */
internal class HeadDatabaseServiceImpl : HeadService {

    private val api = HeadDatabaseAPI()

    override fun head(id: String): ItemStack? =
        if (api.isHead(id)) api.getItemHead(id) else null

    override fun texture(id: String): String? =
        if (api.isHead(id)) api.getBase64(id) else null
}
