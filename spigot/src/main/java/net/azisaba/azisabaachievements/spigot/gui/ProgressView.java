package net.azisaba.azisabaachievements.spigot.gui;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatPeriodState;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.achievement.UnlockEvaluator;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.Map;

/**
 * Answers how far a player is on each achievement, for display.
 */
public final class ProgressView {
    private final PlayerProgress progress;
    private final Map<Key, StatData> stats;
    private final Instant now;

    public ProgressView(@NotNull PlayerProgress progress, @NotNull Map<Key, StatData> stats) {
        this(progress, stats, Instant.now());
    }

    /**
     * @param now the time used to check the period of stats
     */
    public ProgressView(@NotNull PlayerProgress progress, @NotNull Map<Key, StatData> stats, @NotNull Instant now) {
        this.progress = progress;
        this.stats = stats;
        this.now = now;
    }

    @Contract(pure = true)
    public @NotNull Instant getNow() {
        return now;
    }

    /**
     * Returns the stat of the achievement, or null if it has no (known) stat.
     */
    @Contract(pure = true)
    public @Nullable StatData getStat(@NotNull AchievementData data) {
        Key stat = data.getStat();
        return stat == null ? null : stats.get(stat);
    }

    /**
     * Returns the period state of the achievement's stat, or null if the stat has no period (or there is no stat).
     */
    @Contract(pure = true)
    public @Nullable StatPeriodState getPeriodState(@NotNull AchievementData data) {
        StatData stat = getStat(data);
        if (stat == null || !stat.isLimited()) {
            return null;
        }
        return stat.getPeriodState(now);
    }

    /**
     * Returns whether the achievement can be unlocked by its stat now, i.e. its stat is not outside its period.
     * Achievements that can be unlocked count towards the total; ones whose period has not started or has ended do
     * not, unless already unlocked.
     */
    @Contract(pure = true)
    public boolean isAvailable(@NotNull AchievementData data) {
        StatPeriodState state = getPeriodState(data);
        return state == null || state == StatPeriodState.ACTIVE;
    }

    /**
     * Returns whether the achievement is shown in the GUI. Achievements whose period has not started are hidden
     * unless already unlocked.
     */
    @Contract(pure = true)
    public boolean isVisible(@NotNull AchievementData data) {
        return getPeriodState(data) != StatPeriodState.UPCOMING || isUnlocked(data);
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
