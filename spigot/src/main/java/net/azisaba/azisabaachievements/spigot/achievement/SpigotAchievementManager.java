package net.azisaba.azisabaachievements.spigot.achievement;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementManager;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatOperation;
import net.azisaba.azisabaachievements.api.achievement.StatProvider;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.network.PacketSender;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyCreateAchievement;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyCreateStat;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyFetchAchievement;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyUnlockAchievements;
import net.azisaba.azisabaachievements.api.scheduler.TaskScheduler;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import net.azisaba.azisabaachievements.spigot.data.TranslatedAchievement;
import net.azisaba.azisabaachievements.spigot.network.ProxyRequests;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

public class SpigotAchievementManager implements AchievementManager {
    public final Map<UUID, CompletableFuture<AchievementData>> achievementDataCallback = new Object2ObjectOpenHashMap<>();
    public final Map<UUID, CompletableFuture<Optional<AchievementData>>> optionalAchievementDataCallback = new Object2ObjectOpenHashMap<>();
    private final PacketSender packetSender;
    private final ProxyRequests requests;
    private final AchievementDataCache cache;
    private final ProgressSynchronizer progressSynchronizer;
    private final TaskScheduler scheduler;
    private final String serverId;

    public SpigotAchievementManager(
            @NotNull PacketSender packetSender,
            @NotNull ProxyRequests requests,
            @NotNull AchievementDataCache cache,
            @NotNull ProgressSynchronizer progressSynchronizer,
            @NotNull TaskScheduler scheduler,
            @NotNull String serverId
    ) {
        this.packetSender = packetSender;
        this.requests = requests;
        this.cache = cache;
        this.progressSynchronizer = progressSynchronizer;
        this.scheduler = scheduler;
        this.serverId = serverId;
    }

    @Override
    public @NotNull CompletableFuture<@NotNull AchievementData> createAchievement(@NotNull Key key, @Nullable Key stat, long threshold, int point) {
        PacketProxyCreateAchievement packet = new PacketProxyCreateAchievement(key, stat, threshold, point);
        CompletableFuture<AchievementData> future = new CompletableFuture<>();
        achievementDataCallback.put(packet.getSeq(), future);
        packetSender.sendPacket(packet);
        return future;
    }

    @Override
    public @NotNull CompletableFuture<@NotNull Optional<AchievementData>> getAchievement(@NotNull Key key) {
        PacketProxyFetchAchievement packet = new PacketProxyFetchAchievement(key);
        CompletableFuture<Optional<AchievementData>> future = new CompletableFuture<>();
        optionalAchievementDataCallback.put(packet.getSeq(), future);
        packetSender.sendPacket(packet);
        return future;
    }

    @Override
    public @NotNull CompletableFuture<@NotNull StatData> createStat(@NotNull Key key, @NotNull StatType type) {
        PacketProxyCreateStat packet = new PacketProxyCreateStat(key, type);
        return requests.<StatData>send(packet.getSeq(), packet).thenApply(stat -> {
            cache.add(stat);
            return stat;
        });
    }

    @Override
    public @NotNull CompletableFuture<@NotNull Optional<StatData>> getStat(@NotNull Key key) {
        return CompletableFuture.completedFuture(Optional.ofNullable(cache.getStats().get(key)));
    }

    /**
     * Writes the value through the {@link StatProvider} that serves the stat, then syncs the player, which unlocks
     * achievements whose condition is met. Fails while the stat is outside its period.
     */
    @Override
    public @NotNull CompletableFuture<Void> updateStat(@NotNull UUID uuid, @NotNull Key stat, @NotNull StatOperation operation, long value) {
        StatData data = cache.getStats().get(stat);
        if (data == null) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Stat does not exist: " + stat));
        }
        if (!operation.supports(data.getType())) {
            return CompletableFuture.failedFuture(new IllegalArgumentException(
                    operation.name().toLowerCase() + " is not supported for " + data.getType().name().toLowerCase() + " stats"));
        }
        try {
            data.requireActive(Instant.now());
        } catch (IllegalStateException e) {
            return CompletableFuture.failedFuture(e);
        }
        StatProvider provider = StatProviderRouter.getProvider(data);
        if (provider == null) {
            return CompletableFuture.failedFuture(new IllegalStateException("No StatProvider serves " + stat));
        }
        return supplyAsync(() -> {
            provider.updateStat(uuid, data, operation, value);
            progressSynchronizer.sync(uuid);
            return null;
        });
    }

    @Override
    public @NotNull CompletableFuture<Boolean> unlockAchievement(@NotNull UUID uuid, @NotNull Key key) {
        TranslatedAchievement achievement = cache.getAchievements().get(key);
        if (achievement == null) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Achievement does not exist: " + key));
        }
        if (!achievement.getData().isObtainable()) {
            return CompletableFuture.failedFuture(new IllegalArgumentException("Achievement is not obtainable: " + key));
        }
        PacketProxyUnlockAchievements packet = new PacketProxyUnlockAchievements(uuid, serverId, Collections.singleton(key));
        return requests.<List<Key>>send(packet.getSeq(), packet).thenApply(unlocked -> {
            unlocked.forEach(k -> cache.addUnlocked(uuid, k));
            return unlocked.contains(key);
        });
    }

    private <T> @NotNull CompletableFuture<T> supplyAsync(@NotNull Callable<T> callable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        scheduler.builder(() -> {
            try {
                future.complete(callable.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        }).async().schedule();
        return future;
    }

    @Override
    public @NotNull CompletableFuture<Set<AchievementData>> getChildAchievements(@NotNull Key key) {
        if (!cache.getAchievements().containsKey(key)) {
            return CompletableFuture.completedFuture(Collections.emptySet());
        }
        Set<AchievementData> achievements = new HashSet<>();
        for (TranslatedAchievement achievement : cache.getAchievementsAsList()) {
            if (achievement.getData().getKey().parent().equals(key)) {
                achievements.add(achievement.getData());
            }
        }
        return CompletableFuture.completedFuture(achievements);
    }

    @Override
    public void deleteAchievementBlocking(@NotNull Key key) {
        throw new UnsupportedOperationException(); // implementing delete request would be too dangerous
    }

    @Override
    public void deleteAchievementAsync(@NotNull Key key) {
        throw new UnsupportedOperationException(); // implementing delete request would be too dangerous
    }
}
