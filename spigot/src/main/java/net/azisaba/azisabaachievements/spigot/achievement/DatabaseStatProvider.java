package net.azisaba.azisabaachievements.spigot.achievement;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatOperation;
import net.azisaba.azisabaachievements.api.achievement.StatProvider;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyRequestPlayerData;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyUpdateStat;
import net.azisaba.azisabaachievements.spigot.network.ProxyRequests;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.UUID;

/**
 * Built-in {@link StatProvider} that stores stat values in the {@code player_stats} table through the proxy.
 * It is registered with the lowest priority, so any external provider takes precedence. All methods block until the
 * proxy responds, so they must not be called from the main thread.
 */
public final class DatabaseStatProvider implements StatProvider {
    private final ProxyRequests requests;

    public DatabaseStatProvider(@NotNull ProxyRequests requests) {
        this.requests = requests;
    }

    @Override
    public @NotNull Map<Key, Long> getStats(@NotNull UUID playerId) {
        return requestPlayerData(playerId).getStats();
    }

    @Override
    public void updateStat(@NotNull UUID playerId, @NotNull StatData stat, @NotNull StatOperation operation, long value) {
        PacketProxyUpdateStat packet = new PacketProxyUpdateStat(playerId, stat.getKey(), operation, value);
        requests.sendAndWait(packet.getSeq(), packet);
    }

    /**
     * Fetches the stat values stored in the database and the unlocked achievements of a player.
     * @param playerId the player uuid
     * @return the progress
     */
    public @NotNull PlayerProgress requestPlayerData(@NotNull UUID playerId) {
        PacketProxyRequestPlayerData packet = new PacketProxyRequestPlayerData(playerId);
        return requests.sendAndWait(packet.getSeq(), packet);
    }
}
