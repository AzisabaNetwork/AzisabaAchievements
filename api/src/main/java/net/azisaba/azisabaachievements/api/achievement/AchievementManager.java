package net.azisaba.azisabaachievements.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface AchievementManager {
    /**
     * Creates a new achievement. The future will be completed exceptionally if the achievement already exists or the
     * stat does not exist.
     * @param key the achievement key
     * @param stat the stat key, or null for an achievement that is only unlocked directly
     * @param threshold the threshold compared with the stat value (ignored without a stat or for flag stats)
     * @param point the achievement point
     * @return newly created achievement data
     */
    @NotNull
    CompletableFuture<@NotNull AchievementData> createAchievement(@NotNull Key key, @Nullable Key stat, long threshold, int point);

    /**
     * Creates a new achievement without a stat. It can only be unlocked by {@link #unlockAchievement(UUID, Key)}.
     * @param key the achievement key
     * @param point the achievement point
     * @return newly created achievement data
     */
    @NotNull
    default CompletableFuture<@NotNull AchievementData> createAchievement(@NotNull Key key, int point) {
        return createAchievement(key, null, 0, point);
    }

    /**
     * Fetches the achievement data. If the achievement does not exist, the optional will be empty.
     * @param key the achievement key
     * @return the achievement data
     */
    @NotNull
    CompletableFuture<@NotNull Optional<AchievementData>> getAchievement(@NotNull Key key);

    /**
     * Creates a new stat. The future will be completed exceptionally if the stat already exists.
     * @param key the stat key
     * @param type the stat type
     * @return newly created stat data
     */
    @NotNull
    CompletableFuture<@NotNull StatData> createStat(@NotNull Key key, @NotNull StatType type);

    /**
     * Fetches the stat data. If the stat does not exist, the optional will be empty.
     * @param key the stat key
     * @return the stat data
     */
    @NotNull
    CompletableFuture<@NotNull Optional<StatData>> getStat(@NotNull Key key);

    /**
     * Updates a stat value of a player, then evaluates the achievements that refer to the stat. On the server side,
     * the value is written through the registered {@link StatProvider}. The future will be completed exceptionally if
     * the stat does not exist, the stat is outside its period, the operation does not support the stat type, or the
     * provider does not support writes.
     * @param uuid the player uuid
     * @param stat the stat key
     * @param operation the operation
     * @param value the operand (ignored by {@link StatOperation#RESET})
     * @return a future that completes after the value is written
     */
    @NotNull
    CompletableFuture<Void> updateStat(@NotNull UUID uuid, @NotNull Key stat, @NotNull StatOperation operation, long value);

    /**
     * Adds to a {@link StatType#COUNTER} stat.
     * @see #updateStat(UUID, Key, StatOperation, long)
     */
    @NotNull
    default CompletableFuture<Void> addStat(@NotNull UUID uuid, @NotNull Key stat, long amount) {
        return updateStat(uuid, stat, StatOperation.ADD, amount);
    }

    /**
     * Submits a record to a {@link StatType#MAX}, {@link StatType#MIN} or {@link StatType#FLAG} stat.
     * @see #updateStat(UUID, Key, StatOperation, long)
     */
    @NotNull
    default CompletableFuture<Void> recordStat(@NotNull UUID uuid, @NotNull Key stat, long value) {
        return updateStat(uuid, stat, StatOperation.RECORD, value);
    }

    /**
     * Overwrites a stat value.
     * @see #updateStat(UUID, Key, StatOperation, long)
     */
    @NotNull
    default CompletableFuture<Void> setStat(@NotNull UUID uuid, @NotNull Key stat, long value) {
        return updateStat(uuid, stat, StatOperation.SET, value);
    }

    /**
     * Removes the record of a stat.
     * @see #updateStat(UUID, Key, StatOperation, long)
     */
    @NotNull
    default CompletableFuture<Void> resetStat(@NotNull UUID uuid, @NotNull Key stat) {
        return updateStat(uuid, stat, StatOperation.RESET, 0);
    }

    /**
     * Unlocks an achievement directly, regardless of its stat condition. Unlocked achievements stay unlocked even if
     * the stat value or the threshold changes later. The future will be completed exceptionally if the achievement
     * does not exist or is not obtainable.
     * @param uuid the player uuid
     * @param key the achievement key
     * @return true if the achievement was newly unlocked, false if it was already unlocked
     */
    @NotNull
    CompletableFuture<Boolean> unlockAchievement(@NotNull UUID uuid, @NotNull Key key);

    /**
     * Fetches the children of the achievement. If the achievement does not exist, the future will be completed with
     * an empty set.
     * @param key the achievement key
     * @return the list of achievements
     */
    @NotNull
    CompletableFuture<Set<AchievementData>> getChildAchievements(@NotNull Key key);

    /**
     * Deletes an achievement, corresponding unlock data, and translation data. Nothing will happen if the achievement
     * does not exist.
     * @param key the achievement key
     */
    void deleteAchievementBlocking(@NotNull Key key);

    /**
     * Deletes an achievement, corresponding unlock data, and translation data. Nothing will happen if the achievement
     * does not exist.
     * @param key the achievement key
     */
    void deleteAchievementAsync(@NotNull Key key);
}
