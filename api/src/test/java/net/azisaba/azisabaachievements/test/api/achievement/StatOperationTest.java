package net.azisaba.azisabaachievements.test.api.achievement;

import net.azisaba.azisabaachievements.api.achievement.StatOperation;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StatOperationTest {
    @Test
    public void addIsOnlyForCounters() {
        assertEquals(5L, StatOperation.ADD.apply(StatType.COUNTER, null, 5));
        assertEquals(8L, StatOperation.ADD.apply(StatType.COUNTER, 3L, 5));
        assertThrows(IllegalArgumentException.class, () -> StatOperation.ADD.apply(StatType.MAX, 3L, 5));
        assertThrows(ArithmeticException.class, () -> StatOperation.ADD.apply(StatType.COUNTER, Long.MAX_VALUE, 1));
    }

    @Test
    public void recordKeepsTheBestValue() {
        assertEquals(10L, StatOperation.RECORD.apply(StatType.MAX, null, 10));
        assertEquals(10L, StatOperation.RECORD.apply(StatType.MAX, 10L, 3));
        assertEquals(12L, StatOperation.RECORD.apply(StatType.MAX, 10L, 12));
        assertEquals(10L, StatOperation.RECORD.apply(StatType.MIN, null, 10));
        assertEquals(3L, StatOperation.RECORD.apply(StatType.MIN, 10L, 3));
        assertEquals(3L, StatOperation.RECORD.apply(StatType.MIN, 3L, 12));
        assertEquals(1L, StatOperation.RECORD.apply(StatType.FLAG, null, 0));
        assertThrows(IllegalArgumentException.class, () -> StatOperation.RECORD.apply(StatType.COUNTER, 1L, 1));
    }

    @Test
    public void setAndReset() {
        assertEquals(2L, StatOperation.SET.apply(StatType.MIN, 1L, 2));
        assertEquals(1L, StatOperation.SET.apply(StatType.FLAG, null, 5));
        assertEquals(0L, StatOperation.SET.apply(StatType.FLAG, 1L, 0));
        assertNull(StatOperation.RESET.apply(StatType.COUNTER, 5L, 0));
    }

    @Test
    public void typeComparisons() {
        assertTrue(StatType.COUNTER.isMet(null, 0));
        assertFalse(StatType.MAX.isMet(null, 0));
        assertFalse(StatType.MIN.isMet(null, 100));
        assertTrue(StatType.MIN.hasProgress(0L));
        assertFalse(StatType.COUNTER.hasProgress(0L));
    }
}
