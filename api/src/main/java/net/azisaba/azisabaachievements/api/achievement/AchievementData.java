package net.azisaba.azisabaachievements.api.achievement;

import net.azisaba.azisabaachievements.api.AzisabaAchievementsProvider;
import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.util.MagicConstantBitField;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import xyz.acrylicstyle.util.serialization.codec.Codec;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class AchievementData {
    public static final Codec<AchievementData> CODEC =
            Codec.<AchievementData>builder()
                    .group(
                            Codec.LONG.fieldOf("id").getter(AchievementData::getId),
                            Key.CODEC.fieldOf("key").getter(AchievementData::getKey),
                            Key.CODEC.optionalFieldOf("stat").getter(data -> Optional.ofNullable(data.getStat())),
                            Codec.LONG.fieldOf("threshold").getter(AchievementData::getThreshold),
                            Codec.INT.fieldOf("point").getter(AchievementData::getPoint),
                            AchievementHideFlags.CODEC.fieldOf("hidden").getter(AchievementData::getHidden),
                            MagicConstantBitField.codec(AchievementFlags.class).fieldOf("flags").getter(AchievementData::getFlags)
                    )
                    .build((id, key, stat, threshold, point, hidden, flags) ->
                            new AchievementData(id, key, stat, threshold, point, hidden, flags))
                    .named("AchievementData");
    public static final Codec<AchievementData> NETWORK_CODEC =
            Codec.<AchievementData>builder()
                    .group(
                            Key.CODEC.fieldOf("key").getter(AchievementData::getKey),
                            Key.CODEC.optionalFieldOf("stat").getter(data -> Optional.ofNullable(data.getStat())),
                            Codec.LONG.fieldOf("threshold").getter(AchievementData::getThreshold),
                            Codec.INT.fieldOf("point").getter(AchievementData::getPoint),
                            AchievementHideFlags.CODEC.fieldOf("hidden").getter(AchievementData::getHidden),
                            MagicConstantBitField.codec(AchievementFlags.class).fieldOf("flags").getter(AchievementData::getFlags)
                    )
                    .build((key, stat, threshold, point, hidden, flags) ->
                            new AchievementData(-1, key, stat, threshold, point, hidden, flags))
                    .named("AchievementData[Network]");

    private final long id;
    private final Key key;
    private final Key stat;
    private final long threshold;
    private final int point;
    private final AchievementHideFlags hidden;
    private final MagicConstantBitField<AchievementFlags> flags;

    @Contract(pure = true)
    public AchievementData(
            long id,
            @NotNull Key key,
            @Nullable Key stat,
            long threshold,
            int point,
            @NotNull AchievementHideFlags hidden,
            @NotNull MagicConstantBitField<AchievementFlags> flags
    ) {
        this.id = id;
        this.key = Objects.requireNonNull(key, "key");
        this.stat = stat;
        this.threshold = threshold;
        this.point = point;
        this.hidden = Objects.requireNonNull(hidden, "hidden");
        this.flags = Objects.requireNonNull(flags, "flags");
    }

    @Contract(pure = true)
    public long getId() {
        return id;
    }

    @Contract(pure = true)
    @NotNull
    public Key getKey() {
        return key;
    }

    /**
     * Returns the key of the stat this achievement refers to. Achievements without a stat are only unlocked
     * directly (see {@link AchievementManager#unlockAchievement(java.util.UUID, Key)}).
     * @return the stat key, or null if none
     */
    @Contract(pure = true)
    public @Nullable Key getStat() {
        return stat;
    }

    /**
     * Returns the threshold compared with the stat value. Ignored if there is no stat or the stat is a
     * {@link StatType#FLAG}.
     * @return the threshold
     * @see StatType#isMet(Long, long)
     */
    @Contract(pure = true)
    public long getThreshold() {
        return threshold;
    }

    @Contract(pure = true)
    public int getPoint() {
        return point;
    }

    @Contract(pure = true)
    public @NotNull AchievementHideFlags getHidden() {
        return hidden;
    }

    @Contract(pure = true)
    public @NotNull MagicConstantBitField<AchievementFlags> getFlags() {
        return flags;
    }

    /**
     * Returns whether this achievement can be unlocked, i.e. it is neither a category nor unobtainable.
     * @return true if obtainable
     */
    @Contract(pure = true)
    public boolean isObtainable() {
        return !flags.contains(AchievementFlags.CATEGORY) && !flags.contains(AchievementFlags.UNOBTAINABLE);
    }

    @Contract(pure = true)
    public @NotNull CompletableFuture<Set<AchievementData>> getChildren() {
        return AzisabaAchievementsProvider.get().getAchievementManager().getChildAchievements(key);
    }

    @Contract(value = "null -> false", pure = true)
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AchievementData)) return false;
        AchievementData that = (AchievementData) o;
        return getId() == that.getId() && getThreshold() == that.getThreshold() && getPoint() == that.getPoint() &&
                getKey().equals(that.getKey()) && Objects.equals(getStat(), that.getStat()) &&
                getHidden() == that.getHidden() && getFlags().equals(that.getFlags());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getId(), getKey(), getStat(), getThreshold(), getPoint(), getHidden(), getFlags());
    }

    @Override
    public @NotNull String toString() {
        return "AchievementData{" +
                "id=" + id +
                ", key=" + key +
                ", stat=" + stat +
                ", threshold=" + threshold +
                ", point=" + point +
                ", hidden=" + hidden +
                ", flags=[" + String.join(",", flags) + "]" +
                '}';
    }
}
