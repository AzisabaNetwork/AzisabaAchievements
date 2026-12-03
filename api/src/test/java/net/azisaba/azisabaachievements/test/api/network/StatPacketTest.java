package net.azisaba.azisabaachievements.test.api.network;

import io.netty.buffer.Unpooled;
import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementHideFlags;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatOperation;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.network.PacketByteBuf;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyCreateAchievement;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyCreateStat;
import net.azisaba.azisabaachievements.api.network.packet.PacketProxyUpdateStat;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerDataResult;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerPlayerData;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerUpdateStatCallback;
import net.azisaba.azisabaachievements.api.util.Either;
import net.azisaba.azisabaachievements.api.util.MagicConstantBitField;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StatPacketTest {
    private static PacketByteBuf buffer() {
        return new PacketByteBuf(Unpooled.buffer());
    }

    @Test
    public void updateStatPacketRoundTrips() {
        UUID playerId = UUID.randomUUID();
        PacketProxyUpdateStat original =
                new PacketProxyUpdateStat(playerId, Key.key("azisaba:kill/zombie"), StatOperation.RECORD, 7);
        PacketByteBuf buf = buffer();
        original.write(buf);

        PacketProxyUpdateStat decoded = new PacketProxyUpdateStat(buf);
        assertEquals(original.getSeq(), decoded.getSeq());
        assertEquals(playerId, decoded.getPlayerId());
        assertEquals(Key.key("azisaba:kill/zombie"), decoded.getStat());
        assertEquals(StatOperation.RECORD, decoded.getOperation());
        assertEquals(7, decoded.getValue());
    }

    @Test
    public void updateStatCallbackPreservesEmptyValue() {
        UUID seq = UUID.randomUUID();
        PacketByteBuf buf = buffer();
        new PacketServerUpdateStatCallback(seq, Either.right(Optional.empty())).write(buf);
        PacketServerUpdateStatCallback decoded = new PacketServerUpdateStatCallback(buf);
        assertEquals(seq, decoded.getSeq());
        assertFalse(decoded.getResult().getRight().isPresent());

        buf = buffer();
        new PacketServerUpdateStatCallback(seq, Either.right(Optional.of(-5L))).write(buf);
        assertEquals(-5L, new PacketServerUpdateStatCallback(buf).getResult().getRight().orElseThrow());
    }

    @Test
    public void createStatPacketRoundTrips() {
        PacketProxyCreateStat original = new PacketProxyCreateStat(Key.key("azisaba:time/parkour"), StatType.MIN);
        PacketByteBuf buf = buffer();
        original.write(buf);
        PacketProxyCreateStat decoded = new PacketProxyCreateStat(buf);
        assertEquals(original.getSeq(), decoded.getSeq());
        assertEquals(Key.key("azisaba:time/parkour"), decoded.getKey());
        assertEquals(StatType.MIN, decoded.getType());
    }

    @Test
    public void createAchievementPacketPreservesOptionalStat() {
        PacketByteBuf buf = buffer();
        new PacketProxyCreateAchievement(Key.key("azisaba:general/zombie_100"), Key.key("azisaba:kill/zombie"), 100, 5).write(buf);
        PacketProxyCreateAchievement decoded = new PacketProxyCreateAchievement(buf);
        assertEquals(Key.key("azisaba:kill/zombie"), decoded.getStat());
        assertEquals(100, decoded.getThreshold());
        assertEquals(5, decoded.getPoint());

        buf = buffer();
        new PacketProxyCreateAchievement(Key.key("azisaba:general/event"), null, 0, 1).write(buf);
        assertNull(new PacketProxyCreateAchievement(buf).getStat());
    }

    @Test
    public void playerDataPacketRoundTrips() {
        UUID seq = UUID.randomUUID();
        UUID playerId = UUID.randomUUID();
        Map<Key, Long> stats = new HashMap<>();
        stats.put(Key.key("azisaba:kill/zombie"), 523L);
        stats.put(Key.key("azisaba:time/parkour"), 0L);
        PlayerProgress progress = new PlayerProgress(playerId, stats, Collections.singleton(Key.key("azisaba:general/zombie_100")));
        PacketByteBuf buf = buffer();
        new PacketServerPlayerData(seq, Either.right(progress)).write(buf);

        PacketServerPlayerData decoded = new PacketServerPlayerData(buf);
        assertEquals(seq, decoded.getSeq());
        assertEquals(progress, decoded.getResult().getRight());
    }

    @Test
    public void playerDataPacketPreservesError() {
        PacketByteBuf buf = buffer();
        new PacketServerPlayerData(UUID.randomUUID(), Either.left("boom")).write(buf);
        PacketServerPlayerData decoded = new PacketServerPlayerData(buf);
        assertTrue(decoded.getResult().isLeft());
        assertEquals("boom", decoded.getResult().getLeft());
    }

    @Test
    public void dataResultPacketPreservesStatsAndAchievementStat() {
        StatData stat = new StatData(-1, Key.key("azisaba:kill/zombie"), StatType.COUNTER);
        AchievementData withStat = new AchievementData(-1, Key.key("azisaba:general/zombie_10"), stat.getKey(), 10, 1,
                AchievementHideFlags.NEVER, MagicConstantBitField.of(AchievementFlags.class, 0));
        AchievementData withoutStat = new AchievementData(-1, Key.key("azisaba:general/event"), null, 0, 1,
                AchievementHideFlags.NEVER, MagicConstantBitField.of(AchievementFlags.class, 0));
        PacketByteBuf buf = buffer();
        new PacketServerDataResult(Collections.singletonList(stat), Arrays.asList(withStat, withoutStat),
                Collections.emptyList(), Collections.emptyList(), 3).write(buf);

        PacketServerDataResult decoded = new PacketServerDataResult(buf);
        assertEquals(Collections.singletonList(stat), decoded.getStats());
        assertEquals(Arrays.asList(withStat, withoutStat), decoded.getAchievements());
        assertEquals(3, decoded.getPlayerCount());
    }

    @Test
    public void dataResultPacketPreservesStatPeriod() {
        StatData open = new StatData(-1, Key.key("azisaba:kill/zombie"), StatType.COUNTER);
        StatData limited = new StatData(-1, Key.key("event:xmas2026/kills"), StatType.COUNTER,
                Instant.ofEpochMilli(1_798_000_000_000L), Instant.ofEpochMilli(1_798_500_000_000L));
        StatData endOnly = new StatData(-1, Key.key("event:xmas2026/flag"), StatType.FLAG,
                null, Instant.ofEpochMilli(1_798_500_000_000L));
        PacketByteBuf buf = buffer();
        new PacketServerDataResult(Arrays.asList(open, limited, endOnly), Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), 0).write(buf);

        PacketServerDataResult decoded = new PacketServerDataResult(buf);
        assertEquals(Arrays.asList(open, limited, endOnly), decoded.getStats());
    }
}
