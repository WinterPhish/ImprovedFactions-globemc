package io.github.toberocat.improvedfactions.modules.checkpoint.data

import org.jetbrains.exposed.dao.id.IntIdTable

object FactionCheckpoints : IntIdTable("faction_checkpoints") {
    val x = double("x")
    val y = double("y")
    val z = double("z")
    val world = varchar("world", 255)
}