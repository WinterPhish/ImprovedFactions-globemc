package io.github.toberocat.improvedfactions.modules.checkpoint.data

import org.jetbrains.exposed.dao.IntEntity
import org.jetbrains.exposed.dao.IntEntityClass
import org.jetbrains.exposed.dao.id.EntityID

class FactionCheckpoint(id: EntityID<Int>) : IntEntity(id) {
    companion object : IntEntityClass<FactionCheckpoint>(FactionCheckpoints)

    var x by FactionCheckpoints.x
    var y by FactionCheckpoints.y
    var z by FactionCheckpoints.z
    var world by FactionCheckpoints.world
}