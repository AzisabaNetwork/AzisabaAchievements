package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ServerPacketListener;
import net.azisaba.azisabaachievements.api.util.Either;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * This packet is sent from proxy to server to return the result of creating a stat.
 * @see PacketProxyCreateStat
 */
public class PacketServerCreateStatCallback extends Packet<ServerPacketListener> {
    private final UUID seq;
    private final Either<String, StatData> result;

    public PacketServerCreateStatCallback(@NotNull PacketByteBuf buf) {
        super(buf);
        this.seq = buf.readUUID();
        this.result = buf.readEither(PacketByteBuf::readString, b -> b.readWithCodec(StatData.NETWORK_CODEC));
    }

    public PacketServerCreateStatCallback(@NotNull UUID seq, @NotNull Either<@NotNull String, @NotNull StatData> result) {
        super(PacketByteBuf.EMPTY);
        this.seq = seq;
        this.result = result;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(seq);
        buf.writeEither(result, (s, b) -> b.writeString(s), (data, b) -> b.writeWithCodec(data, StatData.NETWORK_CODEC));
    }

    @Override
    public void handle(@NotNull ServerPacketListener packetListener) {
        packetListener.handle(this);
    }

    public @NotNull UUID getSeq() {
        return seq;
    }

    public @NotNull Either<@NotNull String, @NotNull StatData> getResult() {
        return result;
    }
}
