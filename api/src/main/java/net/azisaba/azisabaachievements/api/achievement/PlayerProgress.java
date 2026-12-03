package net.azisaba.azisabaachievements.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.util.ExtraCodecs;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;
import xyz.acrylicstyle.util.serialization.codec.Codec;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Stat values and unlocked achievements of a player.
 */
public final class PlayerProgress {
    public static final Codec<PlayerProgress> CODEC =
            Codec.<PlayerProgress>builder()
                    .group(
                            Codec.UUID.fieldOf("player_id").getter(PlayerProgress::getPlayerId),
                            ExtraCodecs.entry(Key.CODEC, Codec.LONG).list().fieldOf("stats")
                                    .getter(p -> new ArrayList<>(p.getStats().entrySet())),
                            Key.CODEC.list().fieldOf("unlocked").getter(p -> new ArrayList<>(p.getUnlocked()))
                    )
                    .build((playerId, stats, unlocked) -> new PlayerProgress(playerId, toMap(stats), unlocked))
                    .named("PlayerProgress");

    private final UUID playerId;
    private final Map<Key, Long> stats;
    private final Set<Key> unlocked;

    public PlayerProgress(@NotNull UUID playerId, @NotNull Map<Key, Long> stats, @NotNull Collection<Key> unlocked) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.stats = Collections.unmodifiableMap(new HashMap<>(stats));
        this.unlocked = Collections.unmodifiableSet(new HashSet<>(unlocked));
    }

    @Contract(pure = true)
    public static @NotNull PlayerProgress empty(@NotNull UUID playerId) {
        return new PlayerProgress(playerId, Collections.emptyMap(), Collections.emptySet());
    }

    @Contract(pure = true)
    public @NotNull UUID getPlayerId() {
        return playerId;
    }

    /**
     * Returns the stat values keyed by stat key. Stats without a record are absent.
     * @return the stat values
     */
    @Contract(pure = true)
    public @Unmodifiable @NotNull Map<Key, Long> getStats() {
        return stats;
    }

    /**
     * Returns the value of a stat.
     * @param stat the stat key
     * @return the value, or null if not recorded
     */
    @Contract(pure = true)
    public @Nullable Long getStat(@NotNull Key stat) {
        return stats.get(stat);
    }

    /**
     * Returns the keys of unlocked achievements.
     * @return the keys
     */
    @Contract(pure = true)
    public @Unmodifiable @NotNull Set<Key> getUnlocked() {
        return unlocked;
    }

    @Contract(pure = true)
    public boolean isUnlocked(@NotNull Key achievement) {
        return unlocked.contains(achievement);
    }

    /**
     * Returns a copy with the stat values replaced.
     * @param stats the new stat values
     * @return the copy
     */
    @Contract(pure = true)
    public @NotNull PlayerProgress withStats(@NotNull Map<Key, Long> stats) {
        return new PlayerProgress(playerId, stats, unlocked);
    }

    /**
     * Returns a copy with the achievements added to the unlocked set.
     * @param keys the achievement keys
     * @return the copy
     */
    @Contract(pure = true)
    public @NotNull PlayerProgress withUnlocked(@NotNull Collection<Key> keys) {
        Set<Key> set = new HashSet<>(unlocked);
        set.addAll(keys);
        return new PlayerProgress(playerId, stats, set);
    }

    private static @NotNull Map<Key, Long> toMap(@NotNull List<Map.Entry<Key, Long>> entries) {
        Map<Key, Long> map = new HashMap<>();
        for (Map.Entry<Key, Long> entry : entries) {
            map.put(entry.getKey(), entry.getValue());
        }
        return map;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PlayerProgress)) return false;
        PlayerProgress that = (PlayerProgress) o;
        return playerId.equals(that.playerId) && stats.equals(that.stats) && unlocked.equals(that.unlocked);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerId, stats, unlocked);
    }

    @Override
    public @NotNull String toString() {
        return "PlayerProgress{playerId=" + playerId + ", stats=" + stats + ", unlocked=" + unlocked + '}';
    }
}
