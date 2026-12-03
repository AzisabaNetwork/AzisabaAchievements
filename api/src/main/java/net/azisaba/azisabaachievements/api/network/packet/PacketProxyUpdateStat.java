package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.StatOperation;
import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ProxyPacketListener;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * This packet is sent from server to proxy to update a stat value stored in the database. Only used by the built-in
 * stat provider.
 * @see PacketServerUpdateStatCallback
 */
public class PacketProxyUpdateStat extends Packet<ProxyPacketListener> {
    private final UUID seq;
    private final UUID playerId;
    private final Key stat;
    private final StatOperation operation;
    private final long value;

    public PacketProxyUpdateStat(@NotNull PacketByteBuf buf) {
        super(buf);
        this.seq = buf.readUUID();
        this.playerId = buf.readUUID();
        this.stat = buf.readKey();
        this.operation = buf.readEnum(StatOperation.class);
        this.value = buf.readLong();
    }

    public PacketProxyUpdateStat(@NotNull UUID playerId, @NotNull Key stat, @NotNull StatOperation operation, long value) {
        super(PacketByteBuf.EMPTY);
        this.seq = UUID.randomUUID();
        this.playerId = playerId;
        this.stat = stat;
        this.operation = operation;
        this.value = value;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(seq);
        buf.writeUUID(playerId);
        buf.writeKey(stat);
        buf.writeEnum(operation);
        buf.writeLong(value);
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

    public @NotNull Key getStat() {
        return stat;
    }

    public @NotNull StatOperation getOperation() {
        return operation;
    }

    public long getValue() {
        return value;
    }
}
