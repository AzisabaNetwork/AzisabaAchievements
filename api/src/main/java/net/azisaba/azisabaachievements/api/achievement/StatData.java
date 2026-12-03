package net.azisaba.azisabaachievements.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import xyz.acrylicstyle.util.serialization.codec.Codec;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * Definition of a stat. A stat holds one value per player, and any number of achievements can refer to it.
 * <p>
 * A stat may have a period (for events). Outside the period, its values cannot be updated and achievements that refer
 * to it are not unlocked. The start is inclusive and the end is exclusive; either side may be open.
 */
public final class StatData {
    public static final Codec<StatData> CODEC =
            Codec.<StatData>builder()
                    .group(
                            Codec.LONG.fieldOf("id").getter(StatData::getId),
                            Key.CODEC.fieldOf("key").getter(StatData::getKey),
                            StatType.CODEC.fieldOf("type").getter(StatData::getType),
                            Codec.LONG.optionalFieldOf("starts_at").getter(StatData::getStartsAtMillis),
                            Codec.LONG.optionalFieldOf("ends_at").getter(StatData::getEndsAtMillis)
                    )
                    .build((id, key, type, startsAt, endsAt) ->
                            new StatData(id, key, type, toInstant(startsAt), toInstant(endsAt)))
                    .named("StatData");
    public static final Codec<StatData> NETWORK_CODEC =
            Codec.<StatData>builder()
                    .group(
                            Key.CODEC.fieldOf("key").getter(StatData::getKey),
                            StatType.CODEC.fieldOf("type").getter(StatData::getType),
                            Codec.LONG.optionalFieldOf("starts_at").getter(StatData::getStartsAtMillis),
                            Codec.LONG.optionalFieldOf("ends_at").getter(StatData::getEndsAtMillis)
                    )
                    .build((key, type, startsAt, endsAt) ->
                            new StatData(-1, key, type, toInstant(startsAt), toInstant(endsAt)))
                    .named("StatData[Network]");

    private final long id;
    private final Key key;
    private final StatType type;
    private final Instant startsAt;
    private final Instant endsAt;

    @Contract(pure = true)
    public StatData(long id, @NotNull Key key, @NotNull StatType type) {
        this(id, key, type, null, null);
    }

    /**
     * @param startsAt the start of the period (inclusive), or null if open
     * @param endsAt the end of the period (exclusive), or null if open
     * @throws IllegalArgumentException if the start is not before the end
     */
    @Contract(pure = true)
    public StatData(long id, @NotNull Key key, @NotNull StatType type, @Nullable Instant startsAt, @Nullable Instant endsAt) {
        if (startsAt != null && endsAt != null && !startsAt.isBefore(endsAt)) {
            throw new IllegalArgumentException("The start of the period must be before the end: " + startsAt + " >= " + endsAt);
        }
        this.id = id;
        this.key = Objects.requireNonNull(key, "key");
        this.type = Objects.requireNonNull(type, "type");
        this.startsAt = startsAt;
        this.endsAt = endsAt;
    }

    /**
     * Returns the internal id. -1 if the data was received over the network.
     * @return the id
     */
    @Contract(pure = true)
    public long getId() {
        return id;
    }

    @Contract(pure = true)
    public @NotNull Key getKey() {
        return key;
    }

    @Contract(pure = true)
    public @NotNull StatType getType() {
        return type;
    }

    /**
     * Returns the start of the period (inclusive).
     * @return the start, or null if the period has no start
     */
    @Contract(pure = true)
    public @Nullable Instant getStartsAt() {
        return startsAt;
    }

    /**
     * Returns the end of the period (exclusive).
     * @return the end, or null if the period has no end
     */
    @Contract(pure = true)
    public @Nullable Instant getEndsAt() {
        return endsAt;
    }

    /**
     * Returns whether this stat has a period.
     * @return true if the start or the end is set
     */
    @Contract(pure = true)
    public boolean isLimited() {
        return startsAt != null || endsAt != null;
    }

    /**
     * Returns where the time is relative to the period. A stat without a period is always active.
     * @param now the time
     * @return the state
     */
    @Contract(pure = true)
    public @NotNull StatPeriodState getPeriodState(@NotNull Instant now) {
        if (startsAt != null && now.isBefore(startsAt)) {
            return StatPeriodState.UPCOMING;
        }
        if (endsAt != null && !now.isBefore(endsAt)) {
            return StatPeriodState.ENDED;
        }
        return StatPeriodState.ACTIVE;
    }

    /**
     * Returns whether values can be updated and achievements can be unlocked at the time.
     * @param now the time
     * @return true if active
     */
    @Contract(pure = true)
    public boolean isActive(@NotNull Instant now) {
        return getPeriodState(now) == StatPeriodState.ACTIVE;
    }

    /**
     * Throws if values cannot be updated at the time.
     * @param now the time
     * @throws IllegalStateException if the stat is outside its period
     */
    public void requireActive(@NotNull Instant now) {
        switch (getPeriodState(now)) {
            case UPCOMING:
                throw new IllegalStateException("Stat " + key + " has not started yet (starts at " + startsAt + ")");
            case ENDED:
                throw new IllegalStateException("Stat " + key + " has ended (ended at " + endsAt + ")");
            default:
                break;
        }
    }

    /**
     * Returns a copy with the period replaced.
     * @param startsAt the start (inclusive), or null if open
     * @param endsAt the end (exclusive), or null if open
     * @return the copy
     */
    @Contract(pure = true)
    public @NotNull StatData withPeriod(@Nullable Instant startsAt, @Nullable Instant endsAt) {
        return new StatData(id, key, type, startsAt, endsAt);
    }

    private @NotNull Optional<Long> getStartsAtMillis() {
        return Optional.ofNullable(startsAt).map(Instant::toEpochMilli);
    }

    private @NotNull Optional<Long> getEndsAtMillis() {
        return Optional.ofNullable(endsAt).map(Instant::toEpochMilli);
    }

    private static @Nullable Instant toInstant(@Nullable Long millis) {
        return millis == null ? null : Instant.ofEpochMilli(millis);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof StatData)) return false;
        StatData that = (StatData) o;
        return id == that.id && key.equals(that.key) && type == that.type &&
                Objects.equals(startsAt, that.startsAt) && Objects.equals(endsAt, that.endsAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, key, type, startsAt, endsAt);
    }

    @Override
    public @NotNull String toString() {
        return "StatData{id=" + id + ", key=" + key + ", type=" + type + ", startsAt=" + startsAt + ", endsAt=" + endsAt + '}';
    }
}
