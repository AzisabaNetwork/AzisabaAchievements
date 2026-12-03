package net.azisaba.azisabaachievements.cli.achievement

import net.azisaba.azisabaachievements.api.AzisabaAchievementsProvider
import net.azisaba.azisabaachievements.api.Key
import net.azisaba.azisabaachievements.api.achievement.AchievementData
import net.azisaba.azisabaachievements.api.achievement.AchievementManager
import net.azisaba.azisabaachievements.api.achievement.StatData
import net.azisaba.azisabaachievements.api.achievement.StatOperation
import net.azisaba.azisabaachievements.api.achievement.StatType
import net.azisaba.azisabaachievements.api.network.packet.PacketServerPlayerUpdated
import net.azisaba.azisabaachievements.common.sql.DataProvider
import net.azisaba.azisabaachievements.common.sql.DatabaseManager
import net.azisaba.azisabaachievements.common.sql.ProgressStore
import java.util.Optional
import java.util.UUID
import java.util.concurrent.CompletableFuture

object CLIAchievementManager : AchievementManager {
    lateinit var queryExecutor: DatabaseManager

    private fun <T> supply(action: () -> T): CompletableFuture<T> =
        try {
            CompletableFuture.completedFuture(action())
        } catch (t: Throwable) {
            CompletableFuture.failedFuture(t)
        }

    override fun createAchievement(key: Key, stat: Key?, threshold: Long, point: Int): CompletableFuture<AchievementData> =
        supply { ProgressStore.createAchievement(queryExecutor, key, stat, threshold, point) }

    override fun getAchievement(key: Key): CompletableFuture<Optional<AchievementData>> =
        supply { Optional.ofNullable(DataProvider.getAchievementByKey(queryExecutor, key)) }

    override fun createStat(key: Key, type: StatType): CompletableFuture<StatData> =
        supply { ProgressStore.createStat(queryExecutor, key, type) }

    override fun getStat(key: Key): CompletableFuture<Optional<StatData>> =
        supply { Optional.ofNullable(DataProvider.getStatByKey(queryExecutor, key)) }

    /**
     * Writes the value to the database and asks servers where the player is online to re-sync the player, which
     * evaluates unlocks. Offline players are evaluated at their next login.
     */
    override fun updateStat(uuid: UUID, stat: Key, operation: StatOperation, value: Long): CompletableFuture<Void?> =
        supply<Void?> {
            ProgressStore.updateStat(queryExecutor, uuid, stat, operation, value)
            AzisabaAchievementsProvider.get().packetSender.sendPacket(PacketServerPlayerUpdated(uuid))
            null
        }

    override fun unlockAchievement(uuid: UUID, key: Key): CompletableFuture<Boolean> =
        CompletableFuture.failedFuture(
            UnsupportedOperationException("Unlocking directly is not supported by the CLI; use /vachievements player <player> unlock <key>")
        )

    override fun getChildAchievements(key: Key): CompletableFuture<Set<AchievementData>> =
        supply { DataProvider.getChildAchievements(queryExecutor, key) }

    override fun deleteAchievementBlocking(key: Key) {
        try {
            queryExecutor.queryVoid("DELETE FROM `achievements` WHERE `key` = ?") { ps ->
                ps.setString(1, key.toString())
                ps.executeUpdate()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun deleteAchievementAsync(key: Key) {
        deleteAchievementBlocking(key)
    }
}
