package net.azisaba.azisabaachievements.api.achievement;

/**
 * Where the current time is relative to the period of a stat.
 * @see StatData#getPeriodState(java.time.Instant)
 */
public enum StatPeriodState {
    /**
     * The period has not started yet. Values cannot be updated and achievements are not unlocked.
     */
    UPCOMING,
    /**
     * The period is in progress, or the stat has no period.
     */
    ACTIVE,
    /**
     * The period has ended. Values cannot be updated and achievements are not unlocked any more, but unlocks made
     * during the period are kept.
     */
    ENDED,
}
