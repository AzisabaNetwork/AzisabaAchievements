package net.azisaba.azisabaachievements.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class UnlockEvaluator {
    private UnlockEvaluator() {
    }

    /**
     * Returns the keys of achievements whose stat condition is met. Achievements without a stat, categories,
     * unobtainable achievements, and achievements that refer to an unknown stat are never returned.
     * @param achievements the achievement definitions
     * @param stats the stat definitions keyed by stat key
     * @param values the stat values of a player keyed by stat key
     * @return the keys of met achievements
     */
    @NotNull
    public static List<Key> metKeys(
            @NotNull Collection<AchievementData> achievements,
            @NotNull Map<Key, StatData> stats,
            @NotNull Map<Key, Long> values
    ) {
        List<Key> keys = new ArrayList<>();
        for (AchievementData data : achievements) {
            if (isMet(data, stats, values)) {
                keys.add(data.getKey());
            }
        }
        return keys;
    }

    /**
     * Checks whether the stat condition of an achievement is met.
     * @param data the achievement
     * @param stats the stat definitions keyed by stat key
     * @param values the stat values of a player keyed by stat key
     * @return true if met
     */
    @Contract(pure = true)
    public static boolean isMet(
            @NotNull AchievementData data,
            @NotNull Map<Key, StatData> stats,
            @NotNull Map<Key, Long> values
    ) {
        if (!data.isObtainable()) {
            return false;
        }
        Key statKey = data.getStat();
        if (statKey == null) {
            return false;
        }
        StatData stat = stats.get(statKey);
        if (stat == null) {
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
