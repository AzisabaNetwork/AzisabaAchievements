package net.azisaba.azisabaachievements.api.network;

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
import org.jetbrains.annotations.NotNull;

public interface ProxyPacketListener extends PacketListener {
    void handle(@NotNull PacketProxyRequestData packet);
    void handle(@NotNull PacketProxyCreateAchievement packet);
    void handle(@NotNull PacketProxyFetchAchievement packet);
    void handle(@NotNull PacketProxyAddAchievementTranslation packet);
    void handle(@NotNull PacketProxyRequestPlayerData packet);
    void handle(@NotNull PacketProxyClaimRewards packet);
    void handle(@NotNull PacketProxyCompleteRewardDelivery packet);
    void handle(@NotNull PacketProxyUnlockAchievements packet);
    void handle(@NotNull PacketProxyCreateStat packet);
    void handle(@NotNull PacketProxyUpdateStat packet);
}
