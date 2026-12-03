package net.azisaba.azisabaachievements.common.sql;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementHideFlags;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatOperation;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.util.MagicConstantBitField;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Writes stats, stat values, and achievement definitions. Shared by the proxy and the CLI.
 */
public final class ProgressStore {
    private ProgressStore() {
        throw new AssertionError();
    }

    public static @NotNull StatData createStat(@NotNull DatabaseManager db, @NotNull Key key, @NotNull StatType type) throws SQLException {
        return db.query("INSERT INTO `stats` (`key`, `type`) VALUES (?, ?)", ps -> {
            ps.setString(1, key.toString());
            ps.setString(2, type.name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Failed to obtain stat id");
                }
                return new StatData(keys.getLong(1), key, type);
            }
        });
    }

    /**
     * Deletes a stat and all of its values.
     * @throws IllegalArgumentException if the stat does not exist
     * @throws IllegalStateException if an achievement refers to the stat
     */
    public static void deleteStat(@NotNull DatabaseManager db, @NotNull Key key) throws SQLException {
        StatData stat = DataProvider.getStatByKey(db, key);
        if (stat == null) {
            throw new IllegalArgumentException("Stat does not exist: " + key);
        }
        List<Key> references = DataProvider.getAchievementKeysByStat(db, key);
        if (!references.isEmpty()) {
            throw new IllegalStateException("Stat " + key + " is referenced by " + references.size() + " achievement(s): " + references);
        }
        db.queryVoid("DELETE FROM `stats` WHERE `id` = ?", ps -> {
            ps.setLong(1, stat.getId());
            ps.executeUpdate();
        });
    }

    /**
     * Sets the period of a stat. Outside the period, its values cannot be updated and achievements that refer to it are
     * not unlocked. Unlocks made during the period are kept.
     * @param startsAt the start (inclusive), or null if open
     * @param endsAt the end (exclusive), or null if open
     * @return the updated stat
     * @throws IllegalArgumentException if the stat does not exist or the start is not before the end
     */
    public static @NotNull StatData setStatPeriod(
            @NotNull DatabaseManager db,
            @NotNull Key key,
            @Nullable Instant startsAt,
            @Nullable Instant endsAt
    ) throws SQLException {
        StatData stat = DataProvider.getStatByKey(db, key);
        if (stat == null) {
            throw new IllegalArgumentException("Stat does not exist: " + key);
        }
        StatData updated = stat.withPeriod(startsAt, endsAt);
        db.queryVoid("UPDATE `stats` SET `starts_at` = ?, `ends_at` = ? WHERE `id` = ?", ps -> {
            setInstant(ps, 1, startsAt);
            setInstant(ps, 2, endsAt);
            ps.setLong(3, stat.getId());
            ps.executeUpdate();
        });
        return updated;
    }

    private static void setInstant(@NotNull PreparedStatement ps, int index, @Nullable Instant instant) throws SQLException {
        if (instant == null) {
            ps.setNull(index, java.sql.Types.BIGINT);
        } else {
            ps.setLong(index, instant.toEpochMilli());
        }
    }

    /**
     * Creates an achievement.
     * @param stat the stat key, or null for an achievement that is only unlocked directly
     * @throws IllegalArgumentException if the stat does not exist
     */
    public static @NotNull AchievementData createAchievement(
            @NotNull DatabaseManager db,
            @NotNull Key key,
            @Nullable Key stat,
            long threshold,
            int point
    ) throws SQLException {
        Long statId = resolveStatId(db, stat);
        long normalizedThreshold = stat == null ? 0L : threshold;
        return db.query("INSERT INTO `achievements` (`key`, `stat_id`, `threshold`, `point`) VALUES (?, ?, ?, ?)", ps -> {
            ps.setString(1, key.toString());
            if (statId == null) {
                ps.setNull(2, java.sql.Types.BIGINT);
            } else {
                ps.setLong(2, statId);
            }
            ps.setLong(3, normalizedThreshold);
            ps.setInt(4, point);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Failed to obtain achievement id");
                }
                return new AchievementData(keys.getLong(1), key, stat, normalizedThreshold, point,
                        AchievementHideFlags.NEVER, MagicConstantBitField.of(AchievementFlags.class, 0));
            }
        });
    }

    /**
     * Changes the stat and threshold of an achievement. Players who already unlocked the achievement keep it.
     * @param stat the stat key, or null to remove the stat
     * @throws IllegalArgumentException if the achievement or the stat does not exist
     */
    public static void setAchievementStat(
            @NotNull DatabaseManager db,
            @NotNull Key achievement,
            @Nullable Key stat,
            long threshold
    ) throws SQLException {
        Long statId = resolveStatId(db, stat);
        long normalizedThreshold = stat == null ? 0L : threshold;
        int updated = db.query("UPDATE `achievements` SET `stat_id` = ?, `threshold` = ? WHERE `key` = ?", ps -> {
            if (statId == null) {
                ps.setNull(1, java.sql.Types.BIGINT);
            } else {
                ps.setLong(1, statId);
            }
            ps.setLong(2, normalizedThreshold);
            ps.setString(3, achievement.toString());
            return ps.executeUpdate();
        });
        if (updated == 0) {
            throw new IllegalArgumentException("Achievement does not exist: " + achievement);
        }
    }

    /**
     * Removes an unlock record. If the stat condition is still met, the achievement is unlocked again at the next sync.
     * @return true if the player had unlocked the achievement
     */
    public static boolean revokeAchievement(@NotNull DatabaseManager db, @NotNull UUID playerId, @NotNull Key achievement) throws SQLException {
        return db.query("DELETE pu FROM `player_unlocks` pu JOIN `achievements` a ON a.`id` = pu.`achievement_id` " +
                "WHERE pu.`player_id` = ? AND a.`key` = ?", ps -> {
            ps.setString(1, playerId.toString());
            ps.setString(2, achievement.toString());
            return ps.executeUpdate() > 0;
        });
    }

    /**
     * Updates a stat value in a transaction.
     * @return the new value, or null if the record was removed
     * @throws IllegalArgumentException if the stat does not exist or the operation does not support the stat type
     * @throws IllegalStateException if the stat is outside its period
     * @throws ArithmeticException if the value overflows
     */
    public static @Nullable Long updateStat(
            @NotNull DatabaseManager db,
            @NotNull UUID playerId,
            @NotNull Key statKey,
            @NotNull StatOperation operation,
            long value
    ) throws SQLException {
        return db.use(connection -> {
            connection.setAutoCommit(false);
            try {
                StatData stat = getStat(connection, statKey);
                if (stat == null) {
                    throw new IllegalArgumentException("Stat does not exist: " + statKey);
                }
                stat.requireActive(Instant.now());
                Long current = getValueForUpdate(connection, playerId, stat.getId());
                Long next = operation.apply(stat.getType(), current, value);
                if (next == null) {
                    deleteValue(connection, playerId, stat.getId());
                } else if (!next.equals(current)) {
                    saveValue(connection, playerId, stat.getId(), next);
                }
                connection.commit();
                return next;
            } catch (SQLException | RuntimeException throwable) {
                connection.rollback();
                throw throwable;
            } finally {
                connection.setAutoCommit(true);
            }
        });
    }

    private static @Nullable Long resolveStatId(@NotNull DatabaseManager db, @Nullable Key stat) {
        if (stat == null) {
            return null;
        }
        StatData data = DataProvider.getStatByKey(db, stat);
        if (data == null) {
            throw new IllegalArgumentException("Stat does not exist: " + stat);
        }
        return data.getId();
    }

    private static @Nullable StatData getStat(@NotNull Connection connection, @NotNull Key key) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(DataProvider.STAT_SELECT + " WHERE `key` = ?")) {
            statement.setString(1, key.toString());
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? DataProvider.readStat(rs) : null;
            }
        }
    }

    private static @Nullable Long getValueForUpdate(@NotNull Connection connection, @NotNull UUID playerId, long statId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT `value` FROM `player_stats` WHERE `player_id` = ? AND `stat_id` = ? FOR UPDATE")) {
            statement.setString(1, playerId.toString());
            statement.setLong(2, statId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? rs.getLong(1) : null;
            }
        }
    }

    private static void saveValue(@NotNull Connection connection, @NotNull UUID playerId, long statId, long value) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO `player_stats` (`player_id`, `stat_id`, `value`) VALUES (?, ?, ?) " +
                        "ON DUPLICATE KEY UPDATE `value` = VALUES(`value`)", Statement.NO_GENERATED_KEYS)) {
            statement.setString(1, playerId.toString());
            statement.setLong(2, statId);
            statement.setLong(3, value);
            statement.executeUpdate();
        }
    }

    private static void deleteValue(@NotNull Connection connection, @NotNull UUID playerId, long statId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "DELETE FROM `player_stats` WHERE `player_id` = ? AND `stat_id` = ?")) {
            statement.setString(1, playerId.toString());
            statement.setLong(2, statId);
            statement.executeUpdate();
        }
    }
}
