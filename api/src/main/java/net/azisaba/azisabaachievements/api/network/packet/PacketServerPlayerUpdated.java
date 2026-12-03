package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ServerPacketListener;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * This packet is sent from proxy (or CLI) to servers when the stats or unlocked achievements of a player were changed
 * outside a server. Servers where the player is online re-sync the player, which also evaluates unlocks.
 */
public class PacketServerPlayerUpdated extends Packet<ServerPacketListener> {
    private final UUID playerId;

    public PacketServerPlayerUpdated(@NotNull PacketByteBuf buf) {
        super(buf);
        this.playerId = buf.readUUID();
    }

    public PacketServerPlayerUpdated(@NotNull UUID playerId) {
        super(PacketByteBuf.EMPTY);
        this.playerId = playerId;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(playerId);
    }

    @Override
    public void handle(@NotNull ServerPacketListener packetListener) {
        packetListener.handle(this);
    }

    public @NotNull UUID getPlayerId() {
        return playerId;
    }
}
