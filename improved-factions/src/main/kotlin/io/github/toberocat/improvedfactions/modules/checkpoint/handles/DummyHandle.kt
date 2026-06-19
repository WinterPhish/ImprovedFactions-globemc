package io.github.toberocat.improvedfactions.modules.checkpoint.handles

import io.github.toberocat.improvedfactions.factions.Faction
import org.bukkit.Location
import org.bukkit.entity.Player

class DummyCheckpointModuleHandle : CheckpointModuleHandle {
    override fun setCheckpoint(faction: Faction, location: Location) = Unit
    override fun getCheckpoint(faction: Faction): Location? = null
    override fun teleportToFactionCheckpoint(faction: Faction, player: Player) = false
}