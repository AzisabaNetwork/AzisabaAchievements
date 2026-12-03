package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ProxyPacketListener;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * This packet is sent from server to proxy to request the stat values stored in the database and the unlocked
 * achievements of a player.
 * @see PacketServerPlayerData
 */
public class PacketProxyRequestPlayerData extends Packet<ProxyPacketListener> {
    private final UUID seq;
    private final UUID playerId;

    public PacketProxyRequestPlayerData(@NotNull PacketByteBuf buf) {
        super(buf);
        this.seq = buf.readUUID();
        this.playerId = buf.readUUID();
    }

    public PacketProxyRequestPlayerData(@NotNull UUID playerId) {
        super(PacketByteBuf.EMPTY);
        this.seq = UUID.randomUUID();
        this.playerId = playerId;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(seq);
        buf.writeUUID(playerId);
    }

    @Override
    public void handle(@NotNull ProxyPacketListener packetListener) {
        packetListener.handle(this);
    }

    public @NotNull UUID getSeq() {
        return seq;
    }

    public @NotNull UUID getPlayerId() {
        return playerId;
    }
}
