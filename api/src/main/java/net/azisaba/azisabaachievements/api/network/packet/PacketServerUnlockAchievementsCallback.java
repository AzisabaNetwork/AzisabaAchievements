package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ServerPacketListener;
import net.azisaba.azisabaachievements.api.util.Either;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * This packet is sent from proxy to server to return the keys of newly unlocked achievements.
 * @see PacketProxyUnlockAchievements
 */
public class PacketServerUnlockAchievementsCallback extends Packet<ServerPacketListener> {
    private final UUID seq;
    private final Either<String, List<Key>> result;

    public PacketServerUnlockAchievementsCallback(@NotNull PacketByteBuf buf) {
        super(buf);
        this.seq = buf.readUUID();
        this.result = buf.readEither(PacketByteBuf::readString, b -> b.readCollection(ArrayList::new, PacketByteBuf::readKey));
    }

    public PacketServerUnlockAchievementsCallback(@NotNull UUID seq, @NotNull Either<@NotNull String, @NotNull List<Key>> result) {
        super(PacketByteBuf.EMPTY);
        this.seq = seq;
        this.result = result;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(seq);
        buf.writeEither(result, (s, b) -> b.writeString(s), (keys, b) -> b.writeCollection(keys, (key, b2) -> b2.writeKey(key)));
    }

    @Override
    public void handle(@NotNull ServerPacketListener packetListener) {
        packetListener.handle(this);
    }

    public @NotNull UUID getSeq() {
        return seq;
    }

    public @NotNull Either<@NotNull String, @NotNull List<Key>> getResult() {
        return result;
    }
}
