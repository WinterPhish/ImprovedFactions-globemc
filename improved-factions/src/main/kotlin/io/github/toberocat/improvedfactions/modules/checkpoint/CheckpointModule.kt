package io.github.toberocat.improvedfactions.modules.checkpoint

import io.github.toberocat.improvedfactions.modules.checkpoint.handles.CheckpointModuleHandle
import io.github.toberocat.improvedfactions.ImprovedFactionsPlugin
import io.github.toberocat.improvedfactions.commands.processor.checkpointCommandProcessors
import io.github.toberocat.improvedfactions.database.DatabaseManager
import io.github.toberocat.improvedfactions.database.DatabaseManager.loggedTransaction
import io.github.toberocat.improvedfactions.factions.Faction
import io.github.toberocat.improvedfactions.modules.Module
import io.github.toberocat.improvedfactions.modules.checkpoint.data.FactionCheckpoints
import io.github.toberocat.improvedfactions.modules.checkpoint.handles.DummyCheckpointModuleHandle
import io.github.toberocat.improvedfactions.modules.checkpoint.impl.CheckpointModuleHandleImpl
import io.github.toberocat.improvedfactions.user.FactionUser
import io.github.toberocat.improvedfactions.user.factionUser
import org.bukkit.Location
import org.bukkit.entity.Player

object CheckpointModule: Module {
    const val MODULE_NAME = "checkpoint"
    override val moduleName = MODULE_NAME
    override var isEnabled = false


    private var checkpointModuleHandle: CheckpointModuleHandle = DummyCheckpointModuleHandle()

    override fun onEnable(plugin: ImprovedFactionsPlugin) {
        checkpointModuleHandle = CheckpointModuleHandleImpl()
    }

    override fun onLoadDatabase(plugin: ImprovedFactionsPlugin) {
        loggedTransaction { DatabaseManager.createTables(FactionCheckpoints) }
    }

    override fun getCommandProcessors(plugin: ImprovedFactionsPlugin) =
        checkpointCommandProcessors(plugin)

    fun Faction.getCheckpoint() = checkpointModuleHandle.getCheckpoint(this@getCheckpoint)
    fun Faction.setCheckpoint(location: Location) = checkpointModuleHandle.setCheckpoint(this@setCheckpoint, location)
    fun Player.teleportToFactionCheckpoint() = loggedTransaction {
        factionUser().faction()?.let { faction ->
            checkpointModuleHandle.teleportToFactionCheckpoint(
                faction,
                this@teleportToFactionCheckpoint,
            )
        }
    }

    fun FactionUser.teleportToFactionCheckpoint() = loggedTransaction {
        faction()?.let { faction ->
            player()?.let { player ->
                checkpointModuleHandle.teleportToFactionCheckpoint(
                    faction,
                    player
                )
            } ?: false
        }
    }

    fun checkpointPair() = CheckpointModule.moduleName to this
}
