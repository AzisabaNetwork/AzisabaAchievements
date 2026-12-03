package net.azisaba.azisabaachievements.spigot.network;

import net.azisaba.azisabaachievements.api.AzisabaAchievementsProvider;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.network.ServerPacketListener;
import net.azisaba.azisabaachievements.api.network.packet.PacketCommonAchievementUnlocked;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerAddAchievementTranslation;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerCreateAchievementCallback;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerCreateStatCallback;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerDataResult;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerFetchAchievementCallback;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerPlayerData;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerPlayerUpdated;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerRewardAvailable;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerRewardDeliveries;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerUnlockAchievementsCallback;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerUpdateStatCallback;
import net.azisaba.azisabaachievements.spigot.achievement.SpigotAchievementManager;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import net.azisaba.azisabaachievements.spigot.data.TranslatedAchievement;
import net.azisaba.azisabaachievements.spigot.event.AchievementUnlockedEvent;
import net.azisaba.azisabaachievements.spigot.event.AsyncEvent;
import net.azisaba.azisabaachievements.spigot.plugin.SpigotPlugin;
import org.jetbrains.annotations.NotNull;
import org.bukkit.Bukkit;

import java.util.HashMap;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public class SpigotPacketListener implements ServerPacketListener {
    private final SpigotPlugin plugin;

    public SpigotPacketListener(@NotNull SpigotPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void handle(@NotNull PacketCommonAchievementUnlocked packet) {
        plugin.getAchievementDataCache().addUnlocked(packet.getPlayerUniqueId(), packet.getAchievement().getKey());
        AsyncEvent.call(new AchievementUnlockedEvent(packet.getPlayerUniqueId(), packet.getAchievement()));
    }

    @Override
    public void handle(@NotNull PacketServerDataResult packet) {
        AchievementDataCache cache = plugin.getAchievementDataCache();
        /*
        if (!cache.isPending()) {
            return;
        }
        */
        cache.load(packet);
    }

    @Override
    public void handle(@NotNull PacketServerCreateAchievementCallback packet) {
        // add to cache
        if (packet.getResult().isRight()) {
            AchievementDataCache cache = plugin.getAchievementDataCache();
            cache.add(new TranslatedAchievement(packet.getResult().getRight(), new HashMap<>(), 0));
        }

        // process callback
        CompletableFuture<AchievementData> cb = ((SpigotAchievementManager) AzisabaAchievementsProvider.get().getAchievementManager())
                .achievementDataCallback
                .remove(packet.getSeq());
        if (cb == null) {
            return;
        }
        if (packet.getResult().isLeft()) {
            cb.completeExceptionally(new RuntimeException("Proxy returned an error: " + packet.getResult().getLeft()));
        } else {
            cb.complete(packet.getResult().getRight());
        }
    }

    @Override
    public void handle(@NotNull PacketServerFetchAchievementCallback packet) {
        // add to cache
        if (packet.getResult().isRight()) {
            AchievementDataCache cache = plugin.getAchievementDataCache();
            Optional<AchievementData> opt = packet.getResult().getRight();
            opt.ifPresent(data ->
                    cache.getAchievements()
                            .computeIfAbsent(data.getKey(), k -> new TranslatedAchievement(data, new HashMap<>(), 0))
                            .replaceData(data)
            );
        }

        // process callback
        CompletableFuture<Optional<AchievementData>> cb = ((SpigotAchievementManager) AzisabaAchievementsProvider.get().getAchievementManager())
                .optionalAchievementDataCallback
                .remove(packet.getSeq());
        if (cb == null) {
            return;
        }
        if (packet.getResult().isLeft()) {
            cb.completeExceptionally(new RuntimeException("Proxy returned an error: " + packet.getResult().getLeft()));
        } else {
            cb.complete(packet.getResult().getRight());
        }
    }

    @Override
    public void handle(@NotNull PacketServerCreateStatCallback packet) {
        plugin.getProxyRequests().complete(packet.getSeq(), packet.getResult());
    }

    @Override
    public void handle(@NotNull PacketServerUpdateStatCallback packet) {
        plugin.getProxyRequests().complete(packet.getSeq(), packet.getResult());
    }

    @Override
    public void handle(@NotNull PacketServerUnlockAchievementsCallback packet) {
        plugin.getProxyRequests().complete(packet.getSeq(), packet.getResult());
    }

    @Override
    public void handle(@NotNull PacketServerPlayerData packet) {
        plugin.getProxyRequests().complete(packet.getSeq(), packet.getResult());
    }

    @Override
    public void handle(@NotNull PacketServerPlayerUpdated packet) {
        if (Bukkit.getPlayer(packet.getPlayerId()) == null) {
            return;
        }
        plugin.getProgressSynchronizer().syncAsync(packet.getPlayerId());
    }

    @Override
    public void handle(@NotNull PacketServerAddAchievementTranslation packet) {
        AchievementDataCache cache = plugin.getAchievementDataCache();
        TranslatedAchievement achievement = cache.getAchievement(packet.getData().getAchievementKey());
        achievement.addTranslation(packet.getData());
    }

    @Override
    public void handle(@NotNull PacketServerRewardAvailable packet) {
        if (!plugin.getPluginConfig().rewardServerId.equals(packet.getServerId())) {
            return;
        }
        plugin.getRewardDeliveryExecutor().request(packet.getPlayerId());
    }

    @Override
    public void handle(@NotNull PacketServerRewardDeliveries packet) {
        if (!plugin.getPluginConfig().rewardServerId.equals(packet.getServerId())) {
            return;
        }
        if (Bukkit.getPlayer(packet.getPlayerId()) == null) {
            return;
        }
        packet.getDeliveries().forEach(delivery ->
                plugin.getRewardDeliveryExecutor().execute(packet.getPlayerId(), delivery));
    }
}
