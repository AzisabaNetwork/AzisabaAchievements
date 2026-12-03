package net.azisaba.azisabaachievements.api.achievement;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;
import xyz.acrylicstyle.util.serialization.codec.Codec;

/**
 * Type of a stat. The type decides how a value is updated and how it is compared with the threshold of an achievement.
 * A {@code null} value means that the player has no record of the stat.
 */
public enum StatType {
    /**
     * A value that is increased by {@link StatOperation#ADD}. Met when {@code value >= threshold}. No record counts as 0.
     */
    COUNTER,
    /**
     * A best record where higher is better (score, level). {@link StatOperation#RECORD} only keeps a greater value.
     * Met when {@code value >= threshold}.
     */
    MAX,
    /**
     * A best record where lower is better (clear time). {@link StatOperation#RECORD} only keeps a smaller value.
     * Met when {@code value <= threshold}. No record is never met, even if the threshold is positive.
     */
    MIN,
    /**
     * Raised (1) or lowered (0). Met when raised. The threshold of an achievement is ignored.
     */
    FLAG,
    ;

    public static final Codec<StatType> CODEC = Codec.STRING.xmap(StatType::valueOf, StatType::name).named("StatType");

    /**
     * Checks whether the value meets the threshold.
     * @param value the current value, or null if not recorded
     * @param threshold the threshold of the achievement
     * @return true if met
     */
    @Contract(pure = true)
    public boolean isMet(@Nullable Long value, long threshold) {
        switch (this) {
            case COUNTER:
                return (value == null ? 0L : value) >= threshold;
            case MAX:
                return value != null && value >= threshold;
            case MIN:
                return value != null && value <= threshold;
            case FLAG:
                return value != null && value != 0L;
            default:
                throw new AssertionError(this);
        }
    }

    /**
     * Checks whether the player has made any progress on the stat. Used to reveal achievements hidden with
     * {@link AchievementHideFlags#UNLESS_PROGRESS}.
     * @param value the current value, or null if not recorded
     * @return true if the player has made progress
     */
    @Contract(pure = true)
    public boolean hasProgress(@Nullable Long value) {
        if (value == null) {
            return false;
        }
        return this == MIN || value != 0L;
    }
}
