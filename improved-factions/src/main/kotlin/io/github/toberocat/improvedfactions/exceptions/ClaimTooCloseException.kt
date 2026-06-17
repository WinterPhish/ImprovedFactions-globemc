package io.github.toberocat.improvedfactions.exceptions

import io.github.toberocat.improvedfactions.annotations.localization.Localization
import io.github.toberocat.improvedfactions.translation.LocalizedException
import org.bukkit.Chunk

@Localization("base.exceptions.claim-too-close")
class ClaimTooCloseException(chunk: Chunk) : LocalizedException("base.exceptions.claim-too-close", mapOf(
    "x" to chunk.x.toString(),
    "z" to chunk.z.toString()
))
