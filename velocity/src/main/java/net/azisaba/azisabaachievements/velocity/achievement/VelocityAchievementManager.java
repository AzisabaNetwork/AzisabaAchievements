package net.azisaba.azisabaachievements.velocity.achievement;

import net.azisaba.azisabaachievements.api.AzisabaAchievementsProvider;
import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.Logger;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementManager;
import net.azisaba.azisabaachievements.api.achievement.AchievementTranslationData;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatOperation;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerDataResult;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerPlayerUpdated;
import net.azisaba.azisabaachievements.api.scheduler.TaskScheduler;
import net.azisaba.azisabaachievements.common.sql.DataProvider;
import net.azisaba.azisabaachievements.common.sql.DatabaseManager;
import net.azisaba.azisabaachievements.common.sql.ProgressStore;
import net.azisaba.azisabaachievements.common.util.QueryExecutor;
import net.azisaba.azisabaachievements.velocity.reward.RewardService;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

public class VelocityAchievementManager implements AchievementManager {
    public static void sendServerData(@NotNull QueryExecutor queryExecutor) {
        AzisabaAchievementsProvider.get()
                .getScheduler()
                .builder(() -> {
                    Set<StatData> stats = DataProvider.getAllStats(queryExecutor);
                    Set<AchievementData> achievements = DataProvider.getAllAchievements(queryExecutor);
                    Set<AchievementTranslationData> translations = DataProvider.getAllTranslations(queryExecutor);
                    List<Map.Entry<Key, Long>> unlockedCounts = DataProvider.getUnlockedPlayerCounts(queryExecutor);
                    int playerCount = DataProvider.getPlayerCount(queryExecutor);
                    AzisabaAchievementsProvider.get().getPacketSender().sendPacket(
                            new PacketServerDataResult(stats, achievements, translations, unlockedCounts, playerCount));
                }).async().schedule();
    }

    private final DatabaseManager queryExecutor;
    private final RewardService rewardService;
    private final TaskScheduler scheduler;

    public VelocityAchievementManager(
            @NotNull DatabaseManager queryExecutor,
            @NotNull RewardService rewardService,
            @NotNull TaskScheduler scheduler
    ) {
        this.queryExecutor = queryExecutor;
        this.rewardService = rewardService;
        this.scheduler = scheduler;
    }

    private <T> @NotNull CompletableFuture<T> supplyAsync(@NotNull Callable<T> callable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        scheduler.builder(() -> {
            try {
                future.complete(callable.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        }).async().schedule();
        return future;
    }

    @Override
    public @NotNull CompletableFuture<AchievementData> createAchievement(@NotNull Key key, @Nullable Key stat, long threshold, int point) {
        return supplyAsync(() -> ProgressStore.createAchievement(queryExecutor, key, stat, threshold, point));
    }

    @Override
    public @NotNull CompletableFuture<@NotNull Optional<AchievementData>> getAchievement(@NotNull Key key) {
        return supplyAsync(() -> Optional.ofNullable(DataProvider.getAchievementByKey(queryExecutor, key)));
    }

    @Override
    public @NotNull CompletableFuture<@NotNull StatData> createStat(@NotNull Key key, @NotNull StatType type) {
        return supplyAsync(() -> ProgressStore.createStat(queryExecutor, key, type));
    }

    @Override
    public @NotNull CompletableFuture<@NotNull Optional<StatData>> getStat(@NotNull Key key) {
        return supplyAsync(() -> Optional.ofNullable(DataProvider.getStatByKey(queryExecutor, key)));
    }

    /**
     * Updates the value stored in the database, then asks servers where the player is online to re-sync the player.
     * Unlocks are evaluated by those servers (or at the next login).
     */
    @Override
    public @NotNull CompletableFuture<Void> updateStat(@NotNull UUID uuid, @NotNull Key stat, @NotNull StatOperation operation, long value) {
        return supplyAsync(() -> {
            ProgressStore.updateStat(queryExecutor, uuid, stat, operation, value);
            AzisabaAchievementsProvider.get().getPacketSender().sendPacket(new PacketServerPlayerUpdated(uuid));
            return null;
        });
    }

    /**
     * Unlocks an achievement directly. Rewards targeting {@code @origin} are skipped because there is no origin server.
     */
    @Override
    public @NotNull CompletableFuture<Boolean> unlockAchievement(@NotNull UUID uuid, @NotNull Key key) {
        return supplyAsync(() -> {
            AchievementData achievement = DataProvider.getAchievementByKey(queryExecutor, key);
            if (achievement == null) {
                throw new IllegalArgumentException("Achievement does not exist: " + key);
            }
            if (!achievement.isObtainable()) {
                throw new IllegalArgumentException("Achievement is not obtainable: " + key);
            }
            List<RewardService.UnlockResult> results = rewardService.unlock(uuid, Collections.singleton(key), "");
            RewardService.notifyUnlocked(uuid, results);
            return !results.isEmpty();
        });
    }

    @Override
    public @NotNull CompletableFuture<Set<AchievementData>> getChildAchievements(@NotNull Key key) {
        CompletableFuture<Set<AchievementData>> future = new CompletableFuture<>();
        scheduler.builder(() -> {
            try {
                future.complete(DataProvider.getChildAchievements(queryExecutor, key));
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        }).async().schedule();
        return future;
    }

    @Override
    public void deleteAchievementBlocking(@NotNull Key key) {
        long id = DataProvider.getAchievementIdByKey(queryExecutor, key);
        try {
            queryExecutor.queryVoid("DELETE FROM `player_unlocks` WHERE `achievement_id` = ?", ps -> {
                ps.setLong(1, id);
                ps.executeUpdate();
            });
            queryExecutor.queryVoid("DELETE FROM `achievement_translations` WHERE `id` = ?", ps -> {
                ps.setLong(1, id);
                ps.executeUpdate();
            });
            queryExecutor.queryVoid("DELETE FROM `achievements` WHERE `id` = ?", ps -> {
                ps.setLong(1, id);
                ps.executeUpdate();
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void deleteAchievementAsync(@NotNull Key key) {
        scheduler.builder(() -> {
            try {
                deleteAchievementBlocking(key);
            } catch (Exception e) {
                Logger.getCurrentLogger().warn("", e);
            }
        }).async().schedule();
    }
}
