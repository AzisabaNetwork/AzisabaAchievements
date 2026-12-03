package net.azisaba.azisabaachievements.velocity.network;

import net.azisaba.azisabaachievements.api.AzisabaAchievementsProvider;
import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.network.ProxyPacketListener;
import net.azisaba.azisabaachievements.api.network.packet.PacketCommonProxyLeaderChanged;
import net.azisaba.azisabaachievements.api.network.packet.PacketCommonProxyLeaderLeave;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyAddAchievementTranslation;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyClaimRewards;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyCompleteRewardDelivery;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyCreateAchievement;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyCreateStat;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyFetchAchievement;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyRequestData;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyRequestPlayerData;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyUnlockAchievements;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyUpdateStat;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerAddAchievementTranslation;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerCreateAchievementCallback;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerCreateStatCallback;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerFetchAchievementCallback;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerPlayerData;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerRewardDeliveries;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerUnlockAchievementsCallback;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerUpdateStatCallback;
import net.azisaba.azisabaachievements.api.util.Either;
import net.azisaba.azisabaachievements.common.sql.DataProvider;
import net.azisaba.azisabaachievements.common.sql.ProgressStore;
import net.azisaba.azisabaachievements.velocity.achievement.VelocityAchievementManager;
import net.azisaba.azisabaachievements.velocity.plugin.VelocityPlugin;
import net.azisaba.azisabaachievements.velocity.reward.RewardService;
import org.jetbrains.annotations.NotNull;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class VelocityPacketListener implements ProxyPacketListener {
    private final VelocityPlugin plugin;

    public VelocityPacketListener(@NotNull VelocityPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void handle(@NotNull PacketCommonProxyLeaderLeave packet) {
        if (!packet.getServerId().equals(plugin.getServerIdProvider().getId())) {
            plugin.getRedisConnectionLeader().trySwitch();
        }
    }

    @Override
    public void handle(@NotNull PacketCommonProxyLeaderChanged packet) {
        if (!packet.getServerId().equals(plugin.getServerIdProvider().getId())) {
            plugin.getRedisConnectionLeader().trySwitch();
        }
    }

    @Override
    public void handle(@NotNull PacketProxyRequestData packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        VelocityAchievementManager.sendServerData(plugin.getDatabaseManager());
    }

    @Override
    public void handle(@NotNull PacketProxyCreateAchievement packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        AzisabaAchievementsProvider.get()
                .getAchievementManager()
                .createAchievement(packet.getKey(), packet.getStat(), packet.getThreshold(), packet.getPoint())
                .whenComplete((data, throwable) -> {
                    Either<String, AchievementData> either;
                    if (throwable != null) {
                        either = Either.left(errorMessage(throwable));
                    } else {
                        either = Either.right(data);
                    }
                    AzisabaAchievementsProvider.get().getPacketSender().sendPacket(new PacketServerCreateAchievementCallback(packet.getSeq(), either));
                    if (throwable == null) {
                        VelocityAchievementManager.sendServerData(plugin.getDatabaseManager());
                    }
                });
    }

    @Override
    public void handle(@NotNull PacketProxyFetchAchievement packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        AzisabaAchievementsProvider.get()
                .getAchievementManager()
                .getAchievement(packet.getKey())
                .whenComplete((data, throwable) -> {
                    Either<String, Optional<AchievementData>> either;
                    if (throwable != null) {
                        either = Either.left(errorMessage(throwable));
                    } else {
                        either = Either.right(data);
                    }
                    AzisabaAchievementsProvider.get().getPacketSender().sendPacket(new PacketServerFetchAchievementCallback(packet.getSeq(), either));
                });
    }

    @Override
    public void handle(@NotNull PacketProxyCreateStat packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        AzisabaAchievementsProvider.get()
                .getAchievementManager()
                .createStat(packet.getKey(), packet.getType())
                .whenComplete((data, throwable) -> {
                    Either<String, StatData> either = throwable != null ? Either.left(errorMessage(throwable)) : Either.right(data);
                    AzisabaAchievementsProvider.get().getPacketSender().sendPacket(new PacketServerCreateStatCallback(packet.getSeq(), either));
                    if (throwable == null) {
                        VelocityAchievementManager.sendServerData(plugin.getDatabaseManager());
                    }
                });
    }

    @Override
    public void handle(@NotNull PacketProxyUpdateStat packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        AzisabaAchievementsProvider.get().getScheduler().builder(() -> {
            Either<String, Optional<Long>> result;
            try {
                result = Either.right(Optional.ofNullable(ProgressStore.updateStat(
                        plugin.getDatabaseManager(),
                        packet.getPlayerId(),
                        packet.getStat(),
                        packet.getOperation(),
                        packet.getValue())));
            } catch (Throwable throwable) {
                result = Either.left(errorMessage(throwable));
            }
            AzisabaAchievementsProvider.get().getPacketSender().sendPacket(
                    new PacketServerUpdateStatCallback(packet.getSeq(), result));
        }).async().schedule();
    }

    @Override
    public void handle(@NotNull PacketProxyRequestPlayerData packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        AzisabaAchievementsProvider.get().getScheduler().builder(() -> {
            Either<String, PlayerProgress> result;
            try {
                result = Either.right(DataProvider.getPlayerProgress(plugin.getDatabaseManager(), packet.getPlayerId()));
            } catch (Throwable throwable) {
                result = Either.left(errorMessage(throwable));
            }
            AzisabaAchievementsProvider.get().getPacketSender().sendPacket(
                    new PacketServerPlayerData(packet.getSeq(), result));
        }).async().schedule();
    }

    @Override
    public void handle(@NotNull PacketProxyUnlockAchievements packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        AzisabaAchievementsProvider.get().getScheduler().builder(() -> {
            Either<String, List<Key>> result;
            try {
                List<RewardService.UnlockResult> unlocked = plugin.getRewardService().unlock(
                        packet.getPlayerId(),
                        packet.getKeys(),
                        packet.getOriginServerId());
                result = Either.right(unlocked.stream()
                        .map(r -> r.getAchievement().getKey())
                        .collect(Collectors.toList()));
                RewardService.notifyUnlocked(packet.getPlayerId(), unlocked);
            } catch (Throwable throwable) {
                plugin.getLogger().error("Failed to unlock achievements", throwable);
                result = Either.left(errorMessage(throwable));
            }
            AzisabaAchievementsProvider.get().getPacketSender().sendPacket(
                    new PacketServerUnlockAchievementsCallback(packet.getSeq(), result));
        }).async().schedule();
    }

    @Override
    public void handle(@NotNull PacketProxyClaimRewards packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        AzisabaAchievementsProvider.get().getScheduler().builder(() -> {
            try {
                AzisabaAchievementsProvider.get().getPacketSender().sendPacket(
                        new PacketServerRewardDeliveries(
                                packet.getPlayerId(),
                                packet.getServerId(),
                                plugin.getRewardService().claim(packet.getPlayerId(), packet.getServerId())));
            } catch (Exception e) {
                plugin.getLogger().error("Failed to claim achievement rewards", e);
            }
        }).async().schedule();
    }

    @Override
    public void handle(@NotNull PacketProxyCompleteRewardDelivery packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        AzisabaAchievementsProvider.get().getScheduler().builder(() -> {
            try {
                plugin.getRewardService().complete(
                        packet.getDeliveryId(),
                        packet.isSuccessful(),
                        packet.getError());
            } catch (Exception e) {
                plugin.getLogger().error("Failed to complete achievement reward delivery", e);
            }
        }).async().schedule();
    }

    @Override
    public void handle(@NotNull PacketProxyAddAchievementTranslation packet) {
        if (!plugin.getRedisConnectionLeader().isLeader()) {
            return;
        }
        try {
            long achievementId = plugin.getDatabaseManager().query("SELECT `id` FROM `achievements` WHERE `key` = ? LIMIT 1", ps -> {
                ps.setString(1, packet.getData().getAchievementKey().toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getLong("id");
                    } else {
                        return 0L;
                    }
                }
            });
            if (achievementId == 0L) {
                return;
            }
            plugin.getDatabaseManager().queryVoid("INSERT INTO `achievement_translations` (`id`, `lang`, `name`, `description`) " +
                    "VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE `name` = VALUES(`name`), `description` = VALUES(`description`)", ps -> {
                ps.setLong(1, achievementId);
                ps.setString(2, packet.getData().getLanguage());
                ps.setString(3, packet.getData().getName());
                ps.setString(4, packet.getData().getDescription());
                ps.executeUpdate();
                AzisabaAchievementsProvider.get().getPacketSender().sendPacket(new PacketServerAddAchievementTranslation(packet.getData()));
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private static @NotNull String errorMessage(@NotNull Throwable throwable) {
        Throwable cause = throwable;
        while (cause instanceof java.util.concurrent.CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
