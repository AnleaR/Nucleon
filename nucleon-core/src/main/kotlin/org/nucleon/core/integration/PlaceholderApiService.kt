package org.nucleon.core.integration

import me.clip.placeholderapi.PlaceholderAPI
import org.bukkit.entity.Player
import org.nucleon.api.integration.PlaceholderService

/** [PlaceholderService] поверх PlaceholderAPI. */
internal class PlaceholderApiService : PlaceholderService {

    override fun apply(player: Player, text: String): String =
        PlaceholderAPI.setPlaceholders(player, text)
}
