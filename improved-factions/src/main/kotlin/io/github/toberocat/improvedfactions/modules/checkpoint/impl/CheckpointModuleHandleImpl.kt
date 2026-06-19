package io.github.toberocat.improvedfactions.modules.checkpoint.impl

import io.github.toberocat.improvedfactions.modules.checkpoint.handles.CheckpointModuleHandle
import io.github.toberocat.improvedfactions.ImprovedFactionsPlugin
import io.github.toberocat.improvedfactions.factions.Faction
import io.github.toberocat.improvedfactions.modules.checkpoint.CheckpointModule.getCheckpoint
import io.github.toberocat.improvedfactions.modules.checkpoint.data.FactionCheckpoint
import io.github.toberocat.improvedfactions.translation.LocalizedException
import io.github.toberocat.improvedfactions.utils.PlayerTeleporter
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.entity.Player

class CheckpointModuleHandleImpl : CheckpointModuleHandle {
    override fun setCheckpoint(faction: Faction, location: Location) {
        val worldName = location.world?.name ?: throw LocalizedException("checkpoint.messages.invalid-world")
        val factionCheckpoint = getOrCreateCheckpoint(faction.id.value)
        factionCheckpoint.x = location.x
        factionCheckpoint.y = location.y
        factionCheckpoint.z = location.z
        factionCheckpoint.world = worldName
    }

    override fun getCheckpoint(faction: Faction) = FactionCheckpoint.findById(faction.id.value)?.let {
        Bukkit.getWorld(it.world)?.let { world ->
            Location(world, it.x, it.y, it.z)
        }
    }

    override fun teleportToFactionCheckpoint(faction: Faction, player: Player): Boolean {
        val location = faction.getCheckpoint() ?: return false
        PlayerTeleporter(
            ImprovedFactionsPlugin.instance,
            player,
            "checkpoint.messages.teleporting-title",
            "checkpoint.messages.teleporting-subtitle",
            { player.teleport(location) }
        ).startTeleport()

        return true
    }

    private fun getOrCreateCheckpoint(factionId: Int) = FactionCheckpoint.findById(factionId) ?: FactionCheckpoint.new(factionId) {
        x = 0.0
        y = 0.0
        z = 0.0
        world = "world"
    }
}