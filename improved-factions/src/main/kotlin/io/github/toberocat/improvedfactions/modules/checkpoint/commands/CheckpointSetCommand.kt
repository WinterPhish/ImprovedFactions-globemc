package io.github.toberocat.improvedfactions.modules.checkpoint.commands

import io.github.toberocat.improvedfactions.annotations.command.CommandCategory
import io.github.toberocat.improvedfactions.annotations.command.CommandResponse
import io.github.toberocat.improvedfactions.annotations.command.GeneratedCommandMeta
import io.github.toberocat.improvedfactions.commands.CommandProcessResult
import io.github.toberocat.improvedfactions.modules.checkpoint.CheckpointModule
import io.github.toberocat.improvedfactions.modules.checkpoint.CheckpointModule.setCheckpoint
import io.github.toberocat.improvedfactions.permissions.Permissions
import io.github.toberocat.improvedfactions.user.factionUser
import org.bukkit.entity.Player

@GeneratedCommandMeta(
    label = "checkpoint set",
    category = CommandCategory.MANAGE_CATEGORY,
    module = CheckpointModule.MODULE_NAME,
    responses = [
        CommandResponse("setCheckpointSuccess"),
        CommandResponse("setCheckpointFailure"),
        CommandResponse("notInFaction"),
        CommandResponse("noPermission")
    ]
)
abstract class CheckpointSetCommand : CheckpointSetCommandContext() {

    fun process(player: Player): CommandProcessResult {
        val factionUser = player.factionUser()
        if (!factionUser.isInFaction()) {
            return notInFaction()
        }

        if (!factionUser.hasPermission(Permissions.SET_CHECKPOINT)) {
            return noPermission()
        }

        factionUser.faction()?.setCheckpoint(player.location) ?: return setCheckpointFailure()
        return setCheckpointSuccess()
    }
}
