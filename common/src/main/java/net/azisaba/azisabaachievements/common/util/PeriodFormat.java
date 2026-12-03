package net.azisaba.azisabaachievements.common.util;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Parses and formats the period of stats.
 */
public final class PeriodFormat {
    /**
     * The token that means "open" (no start or no end).
     */
    public static final String OPEN = "-";
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private PeriodFormat() {
        throw new AssertionError();
    }

    /**
     * Parses a time. Accepts {@code -} (open), an ISO date ({@code 2026-12-24}, midnight), an ISO local date-time
     * ({@code 2026-12-24T18:00}), or an ISO date-time with an offset or zone ({@code 2026-12-24T18:00+09:00},
     * {@code 2026-12-24T09:00Z}). Times without an offset are read in the given zone.
     * @param text the text
     * @param zone the zone for times without an offset
     * @return the instant, or null if open
     * @throws IllegalArgumentException if the text is not a valid time
     */
    public static @Nullable Instant parse(@NotNull String text, @NotNull ZoneId zone) {
        if (text.equals(OPEN)) {
            return null;
        }
        try {
            return OffsetDateTime.parse(text).toInstant();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return ZonedDateTime.parse(text).toInstant();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDateTime.parse(text).atZone(zone).toInstant();
        } catch (DateTimeParseException ignored) {
        }
        try {
            return LocalDate.parse(text).atStartOfDay(zone).toInstant();
        } catch (DateTimeParseException ignored) {
        }
        throw new IllegalArgumentException("Invalid time: " + text + " (expected e.g. 2026-12-24, 2026-12-24T18:00, 2026-12-24T18:00+09:00 or -)");
    }

    /**
     * Formats a time for display, e.g. {@code 2026-12-24 18:00}.
     * @param instant the instant, or null if open
     * @param zone the zone
     * @return the text, or {@code -} if open
     */
    public static @NotNull String format(@Nullable Instant instant, @NotNull ZoneId zone) {
        if (instant == null) {
            return OPEN;
        }
        return DISPLAY.format(instant.atZone(zone));
    }

    /**
     * Parses a zone id.
     * @param id the zone id, e.g. {@code Asia/Tokyo}
     * @return the zone
     * @throws IllegalArgumentException if the id is invalid
     */
    public static @NotNull ZoneId parseZone(@NotNull String id) {
        try {
            return ZoneId.of(id);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("Invalid timezone: " + id, e);
        }
    }
}
