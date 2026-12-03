package net.azisaba.azisabaachievements.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;

/**
 * Source of per-player stat values. Register an implementation with Bukkit Services:
 * {@code Bukkit.getServicesManager().register(StatProvider.class, impl, plugin, ServicePriority.Normal)}.
 * Keys are stat keys registered in this plugin (for example {@code azisaba:kill/zombie}).
 * <p>
 * Several providers can be registered. Each stat is served by the provider with the highest service priority whose
 * {@link #provides(StatData)} returns true. The built-in database provider is registered with the lowest priority and
 * serves every stat that no other provider claims.
 */
public interface StatProvider {
    /**
     * Returns whether this provider serves the stat, i.e. reads ({@link #getStats(UUID)}) and writes
     * ({@link #updateStat(UUID, StatData, StatOperation, long)}) its values. The default implementation serves every
     * stat. Override it to serve only some stats (for example the stats of an event) and leave the others to the
     * database.
     * @param stat the stat definition
     * @return true if this provider serves the stat
     */
    default boolean provides(@NotNull StatData stat) {
        return true;
    }

    /**
     * Returns the stat values of a player. Stats without a record must be absent from the map (not 0), because
     * {@link StatType#MIN} distinguishes "not recorded" from 0. Values of stats this provider does not serve are
     * ignored.
     * @param playerId the player uuid
     * @return the stat values keyed by stat key
     */
    @NotNull Map<Key, Long> getStats(@NotNull UUID playerId);

    /**
     * Updates a stat value. Called from {@link AchievementManager#updateStat(UUID, Key, StatOperation, long)}.
     * Implementations may use {@link StatOperation#apply(StatType, Long, long)} to compute the new value.
     * Never called while the stat is outside its period.
     * The default implementation does not support writes.
     * @param playerId the player uuid
     * @param stat the stat definition
     * @param operation the operation
     * @param value the operand
     * @throws UnsupportedOperationException if this provider does not support writes
     * @throws IllegalArgumentException if the operation does not support the stat type
     */
    default void updateStat(@NotNull UUID playerId, @NotNull StatData stat, @NotNull StatOperation operation, long value) {
        throw new UnsupportedOperationException("This StatProvider does not support updating stats");
    }
}
