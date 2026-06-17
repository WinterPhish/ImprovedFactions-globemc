package io.github.toberocat.improvedfactions.modules.power.commands

import io.github.toberocat.improvedfactions.annotations.command.CommandCategory
import io.github.toberocat.improvedfactions.annotations.command.CommandResponse
import io.github.toberocat.improvedfactions.annotations.command.GeneratedCommandMeta
import io.github.toberocat.improvedfactions.claims.getFactionClaim
import io.github.toberocat.improvedfactions.commands.CommandProcessResult
import io.github.toberocat.improvedfactions.modules.power.PowerRaidsModule
import io.github.toberocat.improvedfactions.user.factionUser
import io.github.toberocat.improvedfactions.user.noFactionId
import org.bukkit.entity.Player

@GeneratedCommandMeta(
    label = "siege",
    category = CommandCategory.POWER_CATEGORY,
    module = PowerRaidsModule.MODULE_NAME,
    responses = [
        CommandResponse("notInClaim"),
        CommandResponse("notInFaction"),
        CommandResponse("ownClaim"),
        CommandResponse("targetNotNegativePower"),
        CommandResponse("siegeStarted")
    ]
)
abstract class SiegeCommand: SiegeCommandContext() {

    fun process(player: Player): CommandProcessResult {
        val factionUser = player.factionUser()
        if (!factionUser.isInFaction()) {
            return notInFaction()
        }

        val claim = player.location.getFactionClaim()
        if (claim == null || claim.factionId == noFactionId) {
            return notInClaim()
        }
        if (claim.factionId == factionUser.factionId) {
            return ownClaim()
        }
        if ((claim.faction()?.accumulatedPower ?: 0) >= 0) {
            return targetNotNegativePower()
        }

        claim.siegeManager.startSiege(player)
        return siegeStarted("factionName" to (claim.faction()?.name ?: "Unknown"))
    }
}
