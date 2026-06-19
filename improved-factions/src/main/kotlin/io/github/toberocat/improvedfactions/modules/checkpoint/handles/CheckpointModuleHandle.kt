package io.github.toberocat.improvedfactions.modules.checkpoint.handles

import io.github.toberocat.improvedfactions.factions.Faction
import org.bukkit.Location
import org.bukkit.entity.Player

interface CheckpointModuleHandle {
    fun setCheckpoint(faction: Faction, location: Location)
    fun getCheckpoint(faction: Faction): Location?
    fun teleportToFactionCheckpoint(faction: Faction, player: Player): Boolean
}