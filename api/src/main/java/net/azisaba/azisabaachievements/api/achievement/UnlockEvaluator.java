package net.azisaba.azisabaachievements.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class UnlockEvaluator {
    private UnlockEvaluator() {
    }

    /**
     * Same as {@link #metKeys(Collection, Map, Map, Instant)} at the current time.
     */
    @NotNull
    public static List<Key> metKeys(
            @NotNull Collection<AchievementData> achievements,
            @NotNull Map<Key, StatData> stats,
            @NotNull Map<Key, Long> values
    ) {
        return metKeys(achievements, stats, values, Instant.now());
    }

    /**
     * Returns the keys of achievements whose stat condition is met. Achievements without a stat, categories,
     * unobtainable achievements, achievements that refer to an unknown stat, and achievements whose stat is outside
     * its period are never returned.
     * @param achievements the achievement definitions
     * @param stats the stat definitions keyed by stat key
     * @param values the stat values of a player keyed by stat key
     * @param now the time used to check the period of stats
     * @return the keys of met achievements
     */
    @NotNull
    public static List<Key> metKeys(
            @NotNull Collection<AchievementData> achievements,
            @NotNull Map<Key, StatData> stats,
            @NotNull Map<Key, Long> values,
            @NotNull Instant now
    ) {
        List<Key> keys = new ArrayList<>();
        for (AchievementData data : achievements) {
            if (isMet(data, stats, values, now)) {
                keys.add(data.getKey());
            }
        }
        return keys;
    }

    /**
     * Same as {@link #isMet(AchievementData, Map, Map, Instant)} at the current time.
     */
    public static boolean isMet(
            @NotNull AchievementData data,
            @NotNull Map<Key, StatData> stats,
            @NotNull Map<Key, Long> values
    ) {
        return isMet(data, stats, values, Instant.now());
    }

    /**
     * Checks whether the stat condition of an achievement is met. Never met while the stat is outside its period.
     * @param data the achievement
     * @param stats the stat definitions keyed by stat key
     * @param values the stat values of a player keyed by stat key
     * @param now the time used to check the period of the stat
     * @return true if met
     */
    @Contract(pure = true)
    public static boolean isMet(
            @NotNull AchievementData data,
            @NotNull Map<Key, StatData> stats,
            @NotNull Map<Key, Long> values,
            @NotNull Instant now
    ) {
        if (!data.isObtainable()) {
            return false;
        }
        Key statKey = data.getStat();
        if (statKey == null) {
            return false;
        }
        StatData stat = stats.get(statKey);
        if (stat == null || !stat.isActive(now)) {
            return false;
        }
        return stat.getType().isMet(values.get(statKey), data.getThreshold());
    }

    /**
     * Returns the stat type of an achievement.
     * @param data the achievement
     * @param stats the stat definitions keyed by stat key
     * @return the stat type, or null if the achievement has no (known) stat
     */
    @Contract(pure = true)
    public static @Nullable StatType getStatType(@NotNull AchievementData data, @NotNull Map<Key, StatData> stats) {
        Key statKey = data.getStat();
        if (statKey == null) {
            return null;
        }
        StatData stat = stats.get(statKey);
        return stat == null ? null : stat.getType();
    }
}
