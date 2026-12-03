package net.azisaba.azisabaachievements.test.api.achievement;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementHideFlags;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatPeriodState;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.achievement.UnlockEvaluator;
import net.azisaba.azisabaachievements.api.util.MagicConstantBitField;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Collections;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StatPeriodTest {
    private static final Key KILLS = Key.key("event:xmas2026/kills");
    private static final Instant START = Instant.parse("2026-12-24T00:00:00Z");
    private static final Instant END = Instant.parse("2026-12-26T00:00:00Z");

    @Test
    public void startIsInclusiveAndEndIsExclusive() {
        StatData stat = new StatData(1, KILLS, StatType.COUNTER, START, END);
        assertTrue(stat.isLimited());
        assertEquals(StatPeriodState.UPCOMING, stat.getPeriodState(START.minusMillis(1)));
        assertEquals(StatPeriodState.ACTIVE, stat.getPeriodState(START));
        assertEquals(StatPeriodState.ACTIVE, stat.getPeriodState(END.minusMillis(1)));
        assertEquals(StatPeriodState.ENDED, stat.getPeriodState(END));
    }

    @Test
    public void openSides() {
        StatData noPeriod = new StatData(1, KILLS, StatType.COUNTER);
        assertFalse(noPeriod.isLimited());
        assertEquals(StatPeriodState.ACTIVE, noPeriod.getPeriodState(Instant.EPOCH));

        StatData endOnly = new StatData(1, KILLS, StatType.COUNTER, null, END);
        assertEquals(StatPeriodState.ACTIVE, endOnly.getPeriodState(Instant.EPOCH));
        assertEquals(StatPeriodState.ENDED, endOnly.getPeriodState(END));

        StatData startOnly = new StatData(1, KILLS, StatType.COUNTER, START, null);
        assertEquals(StatPeriodState.UPCOMING, startOnly.getPeriodState(Instant.EPOCH));
        assertEquals(StatPeriodState.ACTIVE, startOnly.getPeriodState(Instant.MAX));
    }

    @Test
    public void rejectsEmptyPeriod() {
        assertThrows(IllegalArgumentException.class, () -> new StatData(1, KILLS, StatType.COUNTER, END, START));
        assertThrows(IllegalArgumentException.class, () -> new StatData(1, KILLS, StatType.COUNTER, START, START));
    }

    @Test
    public void requireActiveThrowsOutsidePeriod() {
        StatData stat = new StatData(1, KILLS, StatType.COUNTER, START, END);
        assertThrows(IllegalStateException.class, () -> stat.requireActive(START.minusSeconds(1)));
        assertDoesNotThrow(() -> stat.requireActive(START));
        assertThrows(IllegalStateException.class, () -> stat.requireActive(END));
    }

    @Test
    public void achievementsAreOnlyMetDuringPeriod() {
        Map<Key, StatData> stats = Collections.singletonMap(KILLS, new StatData(1, KILLS, StatType.COUNTER, START, END));
        AchievementData achievement = new AchievementData(1, Key.key("azisaba:event/xmas_kills_10"), KILLS, 10, 1,
                AchievementHideFlags.NEVER, MagicConstantBitField.of(AchievementFlags.class, 0));
        Map<Key, Long> values = Collections.singletonMap(KILLS, 10L);

        assertFalse(UnlockEvaluator.isMet(achievement, stats, values, START.minusSeconds(1)));
        assertTrue(UnlockEvaluator.isMet(achievement, stats, values, START));
        assertFalse(UnlockEvaluator.isMet(achievement, stats, values, END));
        assertEquals(Collections.emptyList(),
                UnlockEvaluator.metKeys(Collections.singletonList(achievement), stats, values, END));
    }
}
