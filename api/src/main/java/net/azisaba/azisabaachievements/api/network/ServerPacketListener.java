package net.azisaba.azisabaachievements.api.network;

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
import org.jetbrains.annotations.NotNull;

public interface ServerPacketListener extends PacketListener {
    void handle(@NotNull PacketServerDataResult packet);
    void handle(@NotNull PacketServerCreateAchievementCallback packet);
    void handle(@NotNull PacketServerFetchAchievementCallback packet);
    void handle(@NotNull PacketServerAddAchievementTranslation packet);
    void handle(@NotNull PacketServerPlayerData packet);
    void handle(@NotNull PacketServerRewardAvailable packet);
    void handle(@NotNull PacketServerRewardDeliveries packet);
    void handle(@NotNull PacketServerCreateStatCallback packet);
    void handle(@NotNull PacketServerUpdateStatCallback packet);
    void handle(@NotNull PacketServerUnlockAchievementsCallback packet);
    void handle(@NotNull PacketServerPlayerUpdated packet);
}
