package org.nucleon.core.integration

import net.milkbowl.vault.economy.Economy
import org.bukkit.OfflinePlayer
import org.nucleon.api.integration.EconomyService

/** [EconomyService] поверх Vault-провайдера экономики. */
internal class VaultEconomyService(private val economy: Economy) : EconomyService {

    override fun balance(player: OfflinePlayer): Double = economy.getBalance(player)

    override fun has(player: OfflinePlayer, amount: Double): Boolean = economy.has(player, amount)

    override fun deposit(player: OfflinePlayer, amount: Double): Boolean =
        economy.depositPlayer(player, amount).transactionSuccess()

    override fun withdraw(player: OfflinePlayer, amount: Double): Boolean =
        economy.withdrawPlayer(player, amount).transactionSuccess()

    override fun format(amount: Double): String = economy.format(amount)
}
