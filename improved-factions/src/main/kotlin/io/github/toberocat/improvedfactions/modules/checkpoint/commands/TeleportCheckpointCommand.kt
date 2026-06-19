package io.github.toberocat.improvedfactions.modules.checkpoint.commands

import io.github.toberocat.improvedfactions.annotations.command.CommandCategory
import io.github.toberocat.improvedfactions.annotations.command.CommandResponse
import io.github.toberocat.improvedfactions.annotations.command.GeneratedCommandMeta
import io.github.toberocat.improvedfactions.commands.CommandProcessResult
import io.github.toberocat.improvedfactions.modules.checkpoint.CheckpointModule
import io.github.toberocat.improvedfactions.modules.checkpoint.CheckpointModule.teleportToFactionCheckpoint
import io.github.toberocat.improvedfactions.permissions.Permissions
import io.github.toberocat.improvedfactions.user.factionUser
import org.bukkit.entity.Player

@GeneratedCommandMeta(
    label = "checkpoint",
    category = CommandCategory.GENERAL_CATEGORY,
    module = CheckpointModule.MODULE_NAME,
    responses = [
        CommandResponse("teleportCheckpointSuccess"),
        CommandResponse("teleportCheckpointFailure"),
        CommandResponse("notInFaction"),
        CommandResponse("noPermission")
    ]
)
abstract class TeleportCheckpointCommand : TeleportCheckpointCommandContext() {

    fun process(player: Player): CommandProcessResult {
        val factionUser = player.factionUser()
        if (!factionUser.isInFaction()) {
            return notInFaction()
        }

        if (!factionUser.hasPermission(Permissions.CHECKPOINT)) {
            return noPermission()
        }

        val success = player.teleportToFactionCheckpoint() ?: false
        return if (success) {
            teleportCheckpointSuccess()
        } else {
            teleportCheckpointFailure()
        }
    }
}
