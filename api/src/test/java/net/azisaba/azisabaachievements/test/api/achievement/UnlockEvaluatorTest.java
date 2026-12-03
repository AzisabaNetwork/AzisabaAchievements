package net.azisaba.azisabaachievements.test.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementHideFlags;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.achievement.UnlockEvaluator;
import net.azisaba.azisabaachievements.api.util.MagicConstantBitField;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class UnlockEvaluatorTest {
    private static final Key ZOMBIE = Key.key("azisaba:kill/zombie");
    private static final Key PARKOUR = Key.key("azisaba:time/parkour");
    private static final Key EVENT = Key.key("azisaba:flag/event");

    private static Map<Key, StatData> stats() {
        Map<Key, StatData> stats = new HashMap<>();
        stats.put(ZOMBIE, new StatData(1, ZOMBIE, StatType.COUNTER));
        stats.put(PARKOUR, new StatData(2, PARKOUR, StatType.MIN));
        stats.put(EVENT, new StatData(3, EVENT, StatType.FLAG));
        return stats;
    }

    @Test
    public void oneStatUnlocksTieredAchievements() {
        AchievementData z10 = achievement("azisaba:general/zombie_10", ZOMBIE, 10, 0);
        AchievementData z100 = achievement("azisaba:general/zombie_100", ZOMBIE, 100, 0);
        AchievementData z1000 = achievement("azisaba:general/zombie_1000", ZOMBIE, 1000, 0);

        List<Key> met = UnlockEvaluator.metKeys(Arrays.asList(z10, z100, z1000), stats(), Collections.singletonMap(ZOMBIE, 523L));
        assertEquals(Arrays.asList(z10.getKey(), z100.getKey()), met);
    }

    @Test
    public void minStatRequiresRecordBelowThreshold() {
        AchievementData fast = achievement("azisaba:general/parkour_fast", PARKOUR, 60_000, 0);

        assertEquals(Collections.emptyList(), UnlockEvaluator.metKeys(Collections.singletonList(fast), stats(), Collections.emptyMap()));
        assertEquals(Collections.emptyList(), UnlockEvaluator.metKeys(Collections.singletonList(fast), stats(), Collections.singletonMap(PARKOUR, 60_001L)));
        assertEquals(Collections.singletonList(fast.getKey()),
                UnlockEvaluator.metKeys(Collections.singletonList(fast), stats(), Collections.singletonMap(PARKOUR, 60_000L)));
    }

    @Test
    public void flagIgnoresThreshold() {
        AchievementData event = achievement("azisaba:general/event", EVENT, 100, 0);
        assertEquals(Collections.emptyList(), UnlockEvaluator.metKeys(Collections.singletonList(event), stats(), Collections.singletonMap(EVENT, 0L)));
        assertEquals(Collections.singletonList(event.getKey()),
                UnlockEvaluator.metKeys(Collections.singletonList(event), stats(), Collections.singletonMap(EVENT, 1L)));
    }

    @Test
    public void ignoresUnobtainableCategoryStatlessAndUnknownStats() {
        AchievementData category = achievement("azisaba:general", ZOMBIE, 1, AchievementFlags.CATEGORY);
        AchievementData legacy = achievement("azisaba:legacy/old", ZOMBIE, 1, AchievementFlags.UNOBTAINABLE);
        AchievementData statless = achievement("azisaba:general/manual", null, 0, 0);
        AchievementData unknown = achievement("azisaba:general/unknown", Key.key("azisaba:unknown"), 0, 0);

        Map<Key, Long> values = new HashMap<>();
        values.put(ZOMBIE, 10L);
        values.put(Key.key("azisaba:unknown"), 10L);
        assertEquals(Collections.emptyList(),
                UnlockEvaluator.metKeys(Arrays.asList(category, legacy, statless, unknown), stats(), values));
    }

    private static AchievementData achievement(String key, Key stat, long threshold, int flags) {
        return new AchievementData(
                1,
                Key.key(key),
                stat,
                threshold,
                0,
                AchievementHideFlags.NEVER,
                MagicConstantBitField.of(AchievementFlags.class, flags)
        );
    }
}
