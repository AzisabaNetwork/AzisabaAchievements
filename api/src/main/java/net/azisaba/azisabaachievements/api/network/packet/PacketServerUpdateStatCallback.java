package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ServerPacketListener;
import net.azisaba.azisabaachievements.api.util.Either;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;

/**
 * This packet is sent from proxy to server to return the new stat value (empty if the record was removed).
 * @see PacketProxyUpdateStat
 */
public class PacketServerUpdateStatCallback extends Packet<ServerPacketListener> {
    private final UUID seq;
    private final Either<String, Optional<Long>> result;

    public PacketServerUpdateStatCallback(@NotNull PacketByteBuf buf) {
        super(buf);
        this.seq = buf.readUUID();
        this.result = buf.readEither(PacketByteBuf::readString, b -> b.readOptional(PacketByteBuf::readLong));
    }

    public PacketServerUpdateStatCallback(@NotNull UUID seq, @NotNull Either<@NotNull String, @NotNull Optional<Long>> result) {
        super(PacketByteBuf.EMPTY);
        this.seq = seq;
        this.result = result;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(seq);
        buf.writeEither(result, (s, b) -> b.writeString(s), (value, b) -> b.writeOptional(value, (l, b2) -> b2.writeLong(l)));
    }

    @Override
    public void handle(@NotNull ServerPacketListener packetListener) {
        packetListener.handle(this);
    }

    public @NotNull UUID getSeq() {
        return seq;
    }

    public @NotNull Either<@NotNull String, @NotNull Optional<Long>> getResult() {
        return result;
    }
}
