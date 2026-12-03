package net.azisaba.azisabaachievements.spigot.achievement;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatProvider;
import net.azisaba.azisabaachievements.api.achievement.UnlockEvaluator;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyUnlockAchievements;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import net.azisaba.azisabaachievements.spigot.data.TranslatedAchievement;
import net.azisaba.azisabaachievements.spigot.event.AsyncEvent;
import net.azisaba.azisabaachievements.spigot.event.PlayerDataUpdatedEvent;
import net.azisaba.azisabaachievements.spigot.plugin.SpigotPlugin;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.stream.Collectors;

/**
 * Loads the stats and unlocked achievements of a player, unlocks achievements whose condition is met, and refreshes
 * the cache.
 */
public final class ProgressSynchronizer {
    private final SpigotPlugin plugin;
    private final AtomicBoolean missingProviderWarned = new AtomicBoolean();

    public ProgressSynchronizer(@NotNull SpigotPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Syncs a player. Blocks until the proxy responds, so it must not be called from the main thread.
     * @param playerId the player uuid
     * @return the synced progress
     */
    public @NotNull PlayerProgress sync(@NotNull UUID playerId) {
        DatabaseStatProvider databaseProvider = plugin.getDatabaseStatProvider();
        PlayerProgress stored = databaseProvider.requestPlayerData(playerId);
        AchievementDataCache cache = plugin.getAchievementDataCache();
        Map<Key, Long> stats = loadStats(playerId, stored, cache.getStats().values());
        PlayerProgress progress = stored.withStats(stats);

        List<AchievementData> definitions = cache.getAchievementsAsList()
                .stream()
                .map(TranslatedAchievement::getData)
                .collect(Collectors.toList());
        List<Key> met = UnlockEvaluator.metKeys(definitions, cache.getStats(), stats, Instant.now())
                .stream()
                .filter(key -> !progress.isUnlocked(key))
                .collect(Collectors.toList());
        PlayerProgress synced = progress;
        if (!met.isEmpty()) {
            PacketProxyUnlockAchievements packet = new PacketProxyUnlockAchievements(
                    playerId,
                    plugin.getPluginConfig().rewardServerId,
                    met
            );
            List<Key> unlocked = plugin.getProxyRequests().sendAndWait(packet.getSeq(), packet);
            synced = progress.withUnlocked(unlocked);
        }
        cache.setPlayerProgress(synced);
        AsyncEvent.call(new PlayerDataUpdatedEvent(cache.getPlayerProgress(playerId)));
        return synced;
    }

    /**
     * Reads the value of each stat from the provider that serves it. A provider that fails is skipped (its stats are
     * treated as not recorded) so that the other stats are still evaluated.
     */
    private @NotNull Map<Key, Long> loadStats(@NotNull UUID playerId, @NotNull PlayerProgress stored, @NotNull Collection<StatData> definitions) {
        DatabaseStatProvider databaseProvider = plugin.getDatabaseStatProvider();
        Map<Key, Long> stats = new HashMap<>();
        Map<StatProvider, Set<Key>> assignment = StatProviderRouter.assign(definitions);
        if (assignment.isEmpty() && !definitions.isEmpty() && missingProviderWarned.compareAndSet(false, true)) {
            plugin.getLogger().warning("No StatProvider registered; player stats will be empty.");
        }
        for (Map.Entry<StatProvider, Set<Key>> entry : assignment.entrySet()) {
            StatProvider provider = entry.getKey();
            Map<Key, Long> values;
            if (provider == databaseProvider) {
                values = stored.getStats();
            } else {
                try {
                    values = provider.getStats(playerId);
                } catch (RuntimeException e) {
                    plugin.getLogger().log(Level.WARNING, "StatProvider " + provider.getClass().getName()
                            + " failed to load the stats of " + playerId, e);
                    continue;
                }
                if (values == null) {
                    continue;
                }
            }
            for (Key key : entry.getValue()) {
                Long value = values.get(key);
                if (value != null) {
                    stats.put(key, value);
                }
            }
        }
        return stats;
    }

    public void syncAsync(@NotNull UUID playerId) {
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                sync(playerId);
            } catch (RuntimeException e) {
                plugin.getLogger().warning("Failed to sync achievements of " + playerId + ": " + e.getMessage());
            }
        });
    }
}
