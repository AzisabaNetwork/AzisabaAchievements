package net.azisaba.azisabaachievements.spigot.achievement;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatProvider;
import net.azisaba.azisabaachievements.api.achievement.UnlockEvaluator;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyUnlockAchievements;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import net.azisaba.azisabaachievements.spigot.data.TranslatedAchievement;
import net.azisaba.azisabaachievements.spigot.event.AsyncEvent;
import net.azisaba.azisabaachievements.spigot.event.PlayerDataUpdatedEvent;
import net.azisaba.azisabaachievements.spigot.plugin.SpigotPlugin;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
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
        StatProvider provider = Bukkit.getServicesManager().load(StatProvider.class);
        Map<Key, Long> stats;
        if (provider == null) {
            if (missingProviderWarned.compareAndSet(false, true)) {
                plugin.getLogger().warning("No StatProvider registered; player stats will be empty.");
            }
            stats = Collections.emptyMap();
        } else if (provider == databaseProvider) {
            stats = stored.getStats();
        } else {
            Map<Key, Long> loaded = provider.getStats(playerId);
            stats = loaded == null ? Collections.emptyMap() : loaded;
        }
        PlayerProgress progress = stored.withStats(stats);

        AchievementDataCache cache = plugin.getAchievementDataCache();
        List<AchievementData> definitions = cache.getAchievementsAsList()
                .stream()
                .map(TranslatedAchievement::getData)
                .collect(Collectors.toList());
        List<Key> met = UnlockEvaluator.metKeys(definitions, cache.getStats(), stats)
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
