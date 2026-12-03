package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ServerPacketListener;
import net.azisaba.azisabaachievements.api.util.Either;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * This packet is sent from proxy to server to return the stat values stored in the database and the unlocked
 * achievements of a player.
 * @see PacketProxyRequestPlayerData
 */
public class PacketServerPlayerData extends Packet<ServerPacketListener> {
    private final UUID seq;
    private final Either<String, PlayerProgress> result;

    public PacketServerPlayerData(@NotNull PacketByteBuf buf) {
        super(buf);
        this.seq = buf.readUUID();
        this.result = buf.readEither(PacketByteBuf::readString, b -> b.readWithCodec(PlayerProgress.CODEC));
    }

    public PacketServerPlayerData(@NotNull UUID seq, @NotNull Either<@NotNull String, @NotNull PlayerProgress> result) {
        super(PacketByteBuf.EMPTY);
        this.seq = seq;
        this.result = result;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(seq);
        buf.writeEither(result, (s, b) -> b.writeString(s), (data, b) -> b.writeWithCodec(data, PlayerProgress.CODEC));
    }

    @Override
    public void handle(@NotNull ServerPacketListener packetListener) {
        packetListener.handle(this);
    }

    public @NotNull UUID getSeq() {
        return seq;
    }

    public @NotNull Either<@NotNull String, @NotNull PlayerProgress> getResult() {
        return result;
    }
}
