package io.github.toberocat.improvedfactions.claims.overclaim

import io.github.toberocat.improvedfactions.ImprovedFactionsPlugin
import io.github.toberocat.improvedfactions.claims.FactionClaim
import io.github.toberocat.improvedfactions.claims.clustering.position.ChunkPosition
import io.github.toberocat.improvedfactions.database.DatabaseManager.loggedTransaction
import io.github.toberocat.improvedfactions.factions.Faction
import io.github.toberocat.improvedfactions.modules.base.BaseModule
import io.github.toberocat.improvedfactions.modules.power.PowerRaidsModule.powerRaidModule
import io.github.toberocat.improvedfactions.translation.getLocaleEnum
import io.github.toberocat.improvedfactions.translation.localize
import io.github.toberocat.improvedfactions.translation.sendLocalized
import io.github.toberocat.improvedfactions.user.factionUser
import io.github.toberocat.improvedfactions.user.noFactionId
import io.github.toberocat.improvedfactions.utils.toAudience
import io.github.toberocat.toberocore.util.MathUtils
import net.kyori.adventure.bossbar.BossBar
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.scheduler.BukkitTask
import java.util.*

class ClaimSiegeManager(private val claim: FactionClaim) {
    private val config = powerRaidModule().config
    private val translatedBossBars = mutableMapOf<Locale, BossBar>()
    private val playerBossBars = mutableMapOf<UUID, MutableSet<BossBar>>()
    private data class SiegeParticipant(val factionId: Int, val intruder: Boolean)

    private val participants = mutableMapOf<UUID, SiegeParticipant>()
    private var task: BukkitTask? = null
    private var siegeProgressSpeed: Double = 0.0
    private var claimIntegrity: Double = 100.0

    companion object {
        private val siegeManagers = mutableMapOf<ChunkPosition, ClaimSiegeManager>()
        data class SiegeOverclaimWindow(val factionId: Int, val originFactionId: Int, val expiresAt: Long)
        private val siegeClaimWindows = mutableMapOf<ChunkPosition, SiegeOverclaimWindow>()

        data class SiegeTemporaryClaim(val factionId: Int, val originFactionId: Int, val expiresAt: Long)
        private val temporarySiegeClaims = mutableMapOf<ChunkPosition, SiegeTemporaryClaim>()

        fun getManager(claim: FactionClaim): ClaimSiegeManager {
            return siegeManagers.computeIfAbsent(ChunkPosition(claim.chunkX, claim.chunkZ, claim.world)) {
                ClaimSiegeManager(
                    claim
                )
            }
        }

        fun remove(claim: FactionClaim) = siegeManagers.remove(ChunkPosition(claim.chunkX, claim.chunkZ, claim.world))

        fun removePlayerFromSieges(player: Player) {
            siegeManagers.values.toList().forEach { it.removeParticipant(player.uniqueId, hidePlayerBossBar = true) }
        }

        fun getTemporaryOverclaim(position: ChunkPosition): SiegeOverclaimWindow? {
            val override = siegeClaimWindows[position] ?: return null
            if (override.expiresAt < System.currentTimeMillis()) {
                siegeClaimWindows.remove(position)
                return null
            }
            return override
        }

        fun clearTemporaryOverclaim(position: ChunkPosition) = siegeClaimWindows.remove(position)

        fun scheduleTemporaryClaim(position: ChunkPosition, factionId: Int, originFactionId: Int, durationMs: Long) {
            println("Temporary claim")
            val expiresAt = System.currentTimeMillis() + durationMs
            temporarySiegeClaims[position] = SiegeTemporaryClaim(factionId, originFactionId, expiresAt)
            val delayTicks = maxOf(1L, durationMs / 50)
            Bukkit.getScheduler().runTaskLater(ImprovedFactionsPlugin.instance, Runnable {
                loggedTransaction {
                    val tempClaim = temporarySiegeClaims.remove(position) // always remove
                    val currentClaim = position.getFactionClaim()
                    if (tempClaim?.expiresAt == expiresAt && currentClaim?.factionId == factionId) {
                        restoreTemporaryClaim(currentClaim, tempClaim.originFactionId)
                    }
                }
            }, delayTicks)
        }

        private fun restoreTemporaryClaim(claim: FactionClaim, originFactionId: Int) {
            val temporaryFaction = claim.faction()
            val originFaction = Faction.findById(originFactionId)
            transferClaim(claim, originFactionId)
            if (originFaction != null) {
                broadcastTemporaryClaimReturned(claim, temporaryFaction, originFaction)
            }
        }

        private fun broadcastTemporaryClaimReturned(
            claim: FactionClaim,
            temporaryFaction: Faction?,
            originFaction: Faction
        ) {
            listOfNotNull(temporaryFaction, originFaction)
                .distinctBy { it.id.value }
                .forEach {
                    it.broadcast(
                        "power.siege.temporary-claim-returned", mapOf(
                            "x" to claim.chunkX.toString(),
                            "z" to claim.chunkZ.toString(),
                            "world" to claim.world
                        )
                    )
                }
        }

        private fun transferClaim(claim: FactionClaim, factionId: Int) {
            BaseModule.claimChunkClusters.removePosition(claim)
            if (Faction.findById(factionId) == null) {
                claim.factionId = noFactionId
                return
            }

            claim.factionId = factionId
            BaseModule.claimChunkClusters.insertFactionPosition(claim, factionId)
        }
    }

    fun enterClaimCombat(player: Player) {
        if (player.uniqueId in participants)
            return
        val factionUser = player.factionUser()
        if (participants.isEmpty() && !factionUser.isInFaction())
            return
        if (participants.isEmpty() && factionUser.factionId == claim.factionId)
            return
        if (participants.isEmpty() && (claim.faction()?.accumulatedPower ?: 0) >= 0)
            return
        if (participants.isEmpty()) {
            player.sendLocalized("power.siege.start")
            return
        }

        addPlayer(player)
    }

    fun startSiege(player: Player) {
        if (player.uniqueId in participants) {
            if (task == null || task?.isCancelled == true) {
                startSiegeTask()
            }
            return
        }
        val factionUser = player.factionUser()
        if (participants.isEmpty() && !factionUser.isInFaction()) {
            player.sendLocalized("power.siege.not-in-faction")
            return
        }
        if (participants.isEmpty() && factionUser.factionId == claim.factionId)
            return
        if (participants.isEmpty() && (claim.faction()?.accumulatedPower ?: 0) >= 0) {
            player.sendLocalized("power.siege.target-not-negative-power")
            return
        }
        if (factionUser.factionId == claim.factionId)
            return
        if (participants.any { it.value.intruder }) {
            player.sendLocalized("power.siege.already-started")
            return
        }

        addPlayer(player)
    }

    fun leaveClaimCombat(player: Player) {
        removeParticipant(player.uniqueId, hidePlayerBossBar = false)
    }

    private fun getBossBar(player: Player) = translatedBossBars.computeIfAbsent(player.getLocaleEnum()) {
        val bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.RED, BossBar.Overlay.NOTCHED_10)
        updateBossBar(it, bar)
        return@computeIfAbsent bar
    }

    private fun updateBossBars() = translatedBossBars.forEach { updateBossBar(it.key, it.value) }

    private fun updateBossBar(locale: Locale, bossBar: BossBar) {
        bossBar.name(
            locale.localize(
                "base.boss-bars.siege", mapOf(
                    "participants" to players.size.toString(),
                    "x" to claim.chunkX.toString(),
                    "z" to claim.chunkZ.toString(),
                    "world" to claim.world
                )
            )
        )
        bossBar.progress((claimIntegrity / 100.0).toFloat())
        bossBar.color(if (siegeProgressSpeed > 0) BossBar.Color.RED else BossBar.Color.GREEN)
    }

    private fun showBossBarFor(player: Player, bossBar: BossBar) {
        playerBossBars.computeIfAbsent(player.uniqueId) { mutableSetOf() }.add(bossBar)
        player.toAudience().showBossBar(bossBar)
    }

    private fun hideBossBarFor(player: Player, bossBar: BossBar) {
        player.toAudience().hideBossBar(bossBar)
        playerBossBars[player.uniqueId]?.remove(bossBar)
        if (playerBossBars[player.uniqueId]?.isEmpty() == true) {
            playerBossBars.remove(player.uniqueId)
        }
    }

    private fun hideAllTrackedBossBars(player: Player) {
        playerBossBars[player.uniqueId]?.toList()?.forEach { hideBossBarFor(player, it) }
    }

    private fun clearAllTrackedBossBars() {
        playerBossBars.toList().forEach { (uuid, bars) ->
            Bukkit.getPlayer(uuid)?.let { player ->
                bars.toList().forEach { player.toAudience().hideBossBar(it) }
            }
        }
        playerBossBars.clear()
    }

    private val players: Set<UUID>
        get() = participants.keys

    private fun isIntruder(player: Player) = player.factionUser().factionId != claim.factionId

    private fun startSiegeTask() {
        if (task != null)
            return

        println("Scheduling new task")
        task = SiegeTask(this).runTaskTimer(ImprovedFactionsPlugin.instance, 0, 20)
        handleSiegeStart()
    }

    fun tickSiege() {
        setIntegrity(claimIntegrity - siegeProgressSpeed)
        updateBossBars()
        if (claimIntegrity <= 0.001)
            handleSiegeVictory()
         else if (claimIntegrity >= 99.999)
             handleSiegeFailure()

    }

    private fun setIntegrity(value: Double) {
        claimIntegrity = MathUtils.clamp(value, 0.0, 100.0)
    }

    private fun stopSiegeTask() {
        println("stop siege task")
        task?.cancel()
        task = null
        remove(claim)
    }

    private fun getAssociatedFactions() = loggedTransaction {
        participants
            .values
            .map { it.factionId }
            .toMutableList()
            .also { it.add(claim.factionId) }
            .distinct()
            .mapNotNull { Faction.findById(it) }
    }

    fun resetState(associatedFactions: Collection<Faction> = getAssociatedFactions()) {
        hideAllBossBars(associatedFactions)
        clearAllTrackedBossBars()
        translatedBossBars.clear()
        participants.clear()
    }

    private fun hideAllBossBars(associatedFactions: Collection<Faction> = getAssociatedFactions()) = loggedTransaction {
        associatedFactions
            .flatMap { it.members().mapNotNull { user -> user.player() } }
            .forEach { player ->
                translatedBossBars.values.forEach { player.toAudience().hideBossBar(it) }
                hideAllTrackedBossBars(player)
            }
    }

    private fun removeParticipant(playerId: UUID, hidePlayerBossBar: Boolean) {
        if (playerId !in participants)
            return

        val associatedFactions = getAssociatedFactions()
        val hadIntruders = participants.any { it.value.intruder }
        participants.remove(playerId)
        Bukkit.getPlayer(playerId)?.let { player ->
            if (hidePlayerBossBar) {
                hideAllTrackedBossBars(player)
                translatedBossBars.values.forEach { player.toAudience().hideBossBar(it) }
            }
        }

        updateSiegeProgressSpeed()
        if (participants.none { it.value.intruder }) {
            siegeProgressSpeed = -config.siegeClaimRecoverySpeed
            if (hadIntruders) {
                broadcastSiegeCancelled(associatedFactions)
            }
            showBossBars(getAssociatedFactions())
            updateBossBars()
        } else {
            updateBossBars()
        }
    }

    private fun updateSiegeProgressSpeed() {
        siegeProgressSpeed = participants.values.sumOf {
            if (it.intruder) config.siegeBreachProgress else -config.siegeResistanceProgress
        }
    }

    private fun showBossBars(associatedFactions: Collection<Faction>) = loggedTransaction {
        associatedFactions
            .flatMap { it.members().mapNotNull { user -> user.player() } }
            .forEach { showBossBarFor(it, getBossBar(it)) }
    }

    private fun broadcastSiegeCancelled(associatedFactions: Collection<Faction>) {
        associatedFactions.forEach {
            it.broadcast(
                "power.siege.cancelled", mapOf(
                    "x" to claim.chunkX.toString(),
                    "z" to claim.chunkZ.toString(),
                    "world" to claim.world
                )
            )
        }
    }

    // Events
    private fun handleSiegeVictory() {
        stopSiegeTask()
        val attackerFactionId = participants.values.firstOrNull { it.intruder }?.factionId
        val associatedFactions = getAssociatedFactions()

        val claimPosition = claim.toPosition()
        if (attackerFactionId != null) {
            scheduleTemporaryClaim(
                claimPosition,
                attackerFactionId,
                claim.factionId,
                config.siegeTemporaryClaimDurationSeconds * 1000
            )
            loggedTransaction { transferClaim(claim, attackerFactionId) }
        }

        associatedFactions
            .forEach {
                it.broadcast(
                    "power.siege.unclaimed", mapOf(
                        "x" to claim.chunkX.toString(),
                        "z" to claim.chunkZ.toString(),
                        "world" to claim.world
                    )
                )
            }
        resetState(associatedFactions)
    }

    private fun handleSiegeFailure() {
        stopSiegeTask()
        val associated = getAssociatedFactions()
        associated.forEach {
            it.broadcast(
                "power.siege.defended", mapOf(
                    "x" to claim.chunkX.toString(),
                    "z" to claim.chunkZ.toString(),
                    "world" to claim.world
                )
            )
        }

        // Determine attackers so we don't remove their title
        val attackerIds = participants.filter { it.value.intruder }.keys

        // Hide the shared localized boss bar for all associated players (attackers and defenders)
        loggedTransaction {
            associated
                .flatMap { it.members().mapNotNull { user -> user.player() } }
                .forEach { player ->
                    // hide the localized boss bar for the player's locale
                    player.toAudience().hideBossBar(getBossBar(player))

                    // also hide any other known translated boss bar instances to catch variations
                    translatedBossBars.values.forEach { bar ->
                        player.toAudience().hideBossBar(bar)
                    }
                }
        }

        // Reset manager state and ensure all boss bars are cleared
        resetState(associated)
    }

    private fun handleSiegeStart() {
        getAssociatedFactions()
            .forEach {
                it.broadcast(
                    "power.siege.started", mapOf(
                        "x" to claim.chunkX.toString(),
                        "z" to claim.chunkZ.toString(),
                        "world" to claim.world
                    )
                )
            }
    }

    private fun addPlayer(player: Player) {
        participants[player.uniqueId] = SiegeParticipant(player.factionUser().factionId, isIntruder(player))
        updateSiegeProgressSpeed()
        showBossBarFor(player, getBossBar(player))

        getAssociatedFactions()
            .flatMap { it.members().mapNotNull { user -> user.player() } }
            .forEach { showBossBarFor(it, getBossBar(it)) }

        if (task == null || task?.isCancelled == true) {
            startSiegeTask()
        }
    }
}
