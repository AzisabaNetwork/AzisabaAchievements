package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ProxyPacketListener;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * This packet is sent from server to proxy to create a new achievement.
 * @see net.azisaba.azisabaachievements.api.achievement.AchievementManager#createAchievement(Key, Key, long, int)
 * @see PacketServerCreateAchievementCallback
 */
public class PacketProxyCreateAchievement extends Packet<ProxyPacketListener> {
    private final UUID seq;
    private final Key key;
    private final Key stat;
    private final long threshold;
    private final int point;

    public PacketProxyCreateAchievement(@NotNull PacketByteBuf buf) {
        super(buf);
        this.seq = buf.readUUID();
        this.key = buf.readKey();
        this.stat = buf.readOptional(PacketByteBuf::readKey).orElse(null);
        this.threshold = buf.readLong();
        this.point = buf.readInt();
    }

    public PacketProxyCreateAchievement(@NotNull Key key, @Nullable Key stat, long threshold, int point) {
        super(PacketByteBuf.EMPTY);
        this.seq = UUID.randomUUID();
        this.key = key;
        this.stat = stat;
        this.threshold = threshold;
        this.point = point;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(seq);
        buf.writeKey(key);
        buf.writeOptional(Optional.ofNullable(stat), (k, b) -> b.writeKey(k));
        buf.writeLong(threshold);
        buf.writeInt(point);
    }

    @Override
    public void handle(@NotNull ProxyPacketListener packetListener) {
        packetListener.handle(this);
    }

    @NotNull
    public UUID getSeq() {
        return seq;
    }

    @NotNull
    public Key getKey() {
        return key;
    }

    public @Nullable Key getStat() {
        return stat;
    }

    public long getThreshold() {
        return threshold;
    }

    public int getPoint() {
        return point;
    }
}
