package net.azisaba.azisabaachievements.spigot.gui;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.achievement.UnlockEvaluator;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Answers how far a player is on each achievement, for display.
 */
public final class ProgressView {
    private final PlayerProgress progress;
    private final Map<Key, StatData> stats;

    public ProgressView(@NotNull PlayerProgress progress, @NotNull Map<Key, StatData> stats) {
        this.progress = progress;
        this.stats = stats;
    }

    @Contract(pure = true)
    public boolean isUnlocked(@NotNull AchievementData data) {
        return progress.isUnlocked(data.getKey());
    }

    /**
     * Returns the stat type of the achievement, or null if it has no (known) stat.
     */
    @Contract(pure = true)
    public @Nullable StatType getStatType(@NotNull AchievementData data) {
        return UnlockEvaluator.getStatType(data, stats);
    }

    /**
     * Returns the stat value of the achievement, or null if it has no stat or the value is not recorded.
     */
    @Contract(pure = true)
    public @Nullable Long getValue(@NotNull AchievementData data) {
        Key stat = data.getStat();
        return stat == null ? null : progress.getStat(stat);
    }

    @Contract(pure = true)
    public boolean hasProgress(@NotNull AchievementData data) {
        if (isUnlocked(data)) {
            return true;
        }
        StatType type = getStatType(data);
        return type != null && type.hasProgress(getValue(data));
    }

    /**
     * Returns how close the player is to unlocking, from 0 to 1, for sorting. Only counter and max stats have
     * intermediate values.
     */
    @Contract(pure = true)
    public double getCompletion(@NotNull AchievementData data) {
        if (isUnlocked(data)) {
            return 1.0;
        }
        StatType type = getStatType(data);
        Long value = getValue(data);
        if ((type != StatType.COUNTER && type != StatType.MAX) || value == null || data.getThreshold() <= 0) {
            return 0.0;
        }
        return Math.max(0.0, Math.min(1.0, (double) value / data.getThreshold()));
    }
}
