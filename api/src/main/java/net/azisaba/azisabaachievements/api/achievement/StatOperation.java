package net.azisaba.azisabaachievements.api.achievement;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * An operation that updates a stat value.
 */
public enum StatOperation {
    /**
     * Adds the value. Only for {@link StatType#COUNTER}.
     */
    ADD,
    /**
     * Submits a new record. {@link StatType#MAX} keeps the greater value, {@link StatType#MIN} keeps the smaller value,
     * and {@link StatType#FLAG} is raised (the value is ignored). Not for {@link StatType#COUNTER}.
     */
    RECORD,
    /**
     * Overwrites the value unconditionally. For {@link StatType#FLAG}, any non-zero value raises the flag and 0 lowers
     * it.
     */
    SET,
    /**
     * Removes the record (the value becomes "not recorded"). The value is ignored.
     */
    RESET,
    ;

    /**
     * Checks whether this operation can be applied to the stat type.
     * @param type the stat type
     * @return true if supported
     */
    @Contract(pure = true)
    public boolean supports(@NotNull StatType type) {
        switch (this) {
            case ADD:
                return type == StatType.COUNTER;
            case RECORD:
                return type != StatType.COUNTER;
            case SET:
            case RESET:
                return true;
            default:
                throw new AssertionError(this);
        }
    }

    /**
     * Computes the new value.
     * @param type the stat type
     * @param current the current value, or null if not recorded
     * @param value the operand
     * @return the new value, or null if the record should be removed
     * @throws IllegalArgumentException if this operation does not support the stat type
     * @throws ArithmeticException if the value overflows
     */
    @Contract(pure = true)
    public @Nullable Long apply(@NotNull StatType type, @Nullable Long current, long value) {
        if (!supports(type)) {
            throw new IllegalArgumentException(name().toLowerCase() + " is not supported for " + type.name().toLowerCase() + " stats");
        }
        switch (this) {
            case ADD:
                return Math.addExact(current == null ? 0L : current, value);
            case RECORD:
                if (type == StatType.FLAG) {
                    return 1L;
                }
                if (current == null) {
                    return value;
                }
                return type == StatType.MAX ? Math.max(current, value) : Math.min(current, value);
            case SET:
                if (type == StatType.FLAG) {
                    return value == 0L ? 0L : 1L;
                }
                return value;
            case RESET:
                return null;
            default:
                throw new AssertionError(this);
        }
    }
}
