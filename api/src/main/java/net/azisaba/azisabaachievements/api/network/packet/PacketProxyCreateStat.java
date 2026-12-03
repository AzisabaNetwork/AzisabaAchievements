package net.azisaba.azisabaachievements.api.network.packet;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.network.Packet;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.ProxyPacketListener;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * This packet is sent from server to proxy to create a new stat.
 * @see net.azisaba.azisabaachievements.api.achievement.AchievementManager#createStat(Key, StatType)
 * @see PacketServerCreateStatCallback
 */
public class PacketProxyCreateStat extends Packet<ProxyPacketListener> {
    private final UUID seq;
    private final Key key;
    private final StatType type;

    public PacketProxyCreateStat(@NotNull PacketByteBuf buf) {
        super(buf);
        this.seq = buf.readUUID();
        this.key = buf.readKey();
        this.type = buf.readEnum(StatType.class);
    }

    public PacketProxyCreateStat(@NotNull Key key, @NotNull StatType type) {
        super(PacketByteBuf.EMPTY);
        this.seq = UUID.randomUUID();
        this.key = key;
        this.type = type;
    }

    @Override
    public void write(@NotNull PacketByteBuf buf) {
        buf.writeUUID(seq);
        buf.writeKey(key);
        buf.writeEnum(type);
    }

    @Override
    public void handle(@NotNull ProxyPacketListener packetListener) {
        packetListener.handle(this);
    }

    public @NotNull UUID getSeq() {
        return seq;
    }

    public @NotNull Key getKey() {
        return key;
    }

    public @NotNull StatType getType() {
        return type;
    }
}
