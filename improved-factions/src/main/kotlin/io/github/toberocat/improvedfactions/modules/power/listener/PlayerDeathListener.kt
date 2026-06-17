package io.github.toberocat.improvedfactions.modules.power.listener

import io.github.toberocat.improvedfactions.claims.overclaim.ClaimSiegeManager
import io.github.toberocat.improvedfactions.database.DatabaseManager.loggedTransaction
import io.github.toberocat.improvedfactions.modules.base.BaseModule
import io.github.toberocat.improvedfactions.modules.power.impl.FactionPowerRaidModuleHandleImpl
import io.github.toberocat.improvedfactions.user.factionUser
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerQuitEvent

class PlayerDeathListener(private val powerRaidModuleHandleImpl: FactionPowerRaidModuleHandleImpl) : Listener {

    @EventHandler
    private fun onDeath(event: PlayerDeathEvent) {
        if (event.entity.world.name !in BaseModule.config.allowedWorlds)
            return

        ClaimSiegeManager.removePlayerFromSieges(event.entity)
        loggedTransaction {
            val faction = event.entity.factionUser().faction() ?: return@loggedTransaction
            powerRaidModuleHandleImpl.playerDie(faction)
        }
    }

    @EventHandler
    private fun onQuit(event: PlayerQuitEvent) {
        ClaimSiegeManager.removePlayerFromSieges(event.player)
    }
}
