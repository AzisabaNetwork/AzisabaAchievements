package net.azisaba.azisabaachievements.common.sql;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementHideFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementTranslationData;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.util.MagicConstantBitField;
import net.azisaba.azisabaachievements.common.data.PlayerData;
import net.azisaba.azisabaachievements.common.util.QueryExecutor;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@SuppressWarnings("PatternValidation") // Adding @Subst at every method is annoying
public class DataProvider {
    /**
     * Selects the columns read by {@link #readAchievement(ResultSet)}. Append a {@code WHERE} clause as needed.
     */
    public static final String ACHIEVEMENT_SELECT =
            "SELECT a.`id`, a.`key`, s.`key` AS `stat_key`, a.`threshold`, a.`point`, a.`hidden`, a.`flags` " +
                    "FROM `achievements` a LEFT JOIN `stats` s ON s.`id` = a.`stat_id`";

    @Contract(pure = true)
    public static @NotNull AchievementData readAchievement(@NotNull ResultSet rs) throws SQLException {
        String statKey = rs.getString("stat_key");
        return new AchievementData(
                rs.getLong("id"),
                Key.key(rs.getString("key")),
                statKey == null ? null : Key.key(statKey),
                rs.getLong("threshold"),
                rs.getInt("point"),
                AchievementHideFlags.values()[rs.getInt("hidden")],
                MagicConstantBitField.of(AchievementFlags.class, rs.getInt("flags"))
        );
    }

    /**
     * Selects the columns read by {@link #readStat(ResultSet)}. Append a {@code WHERE} clause as needed.
     */
    public static final String STAT_SELECT = "SELECT `id`, `key`, `type`, `starts_at`, `ends_at` FROM `stats`";

    @Contract(pure = true)
    public static @NotNull StatData readStat(@NotNull ResultSet rs) throws SQLException {
        return new StatData(
                rs.getLong("id"),
                Key.key(rs.getString("key")),
                StatType.valueOf(rs.getString("type")),
                readInstant(rs, "starts_at"),
                readInstant(rs, "ends_at")
        );
    }

    private static @Nullable Instant readInstant(@NotNull ResultSet rs, @NotNull String column) throws SQLException {
        long millis = rs.getLong(column);
        return rs.wasNull() ? null : Instant.ofEpochMilli(millis);
    }

    @Contract(pure = true)
    public static @Nullable Key getAchievementKeyById(@NotNull QueryExecutor queryExecutor, long id) {
        try {
            return queryExecutor.query("SELECT `key` FROM `achievements` WHERE `id` = ?", ps -> {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Key.key(rs.getString("key"));
                    }
                    return null;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
    @Contract(pure = true)
    public static long getAchievementIdByKey(@NotNull QueryExecutor queryExecutor, @NotNull Key key) {
        try {
            return queryExecutor.query("SELECT `id` FROM `achievements` WHERE `key` = ?", ps -> {
                ps.setString(1, key.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getLong("id");
                    }
                    return -1L;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    @Nullable
    public static AchievementData getAchievementById(@NotNull QueryExecutor queryExecutor, long id) {
        try {
            return queryExecutor.query(ACHIEVEMENT_SELECT + " WHERE a.`id` = ?", ps -> {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? readAchievement(rs) : null;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    @Nullable
    public static AchievementData getAchievementByKey(@NotNull QueryExecutor queryExecutor, @NotNull Key key) {
        try {
            return queryExecutor.query(ACHIEVEMENT_SELECT + " WHERE a.`key` = ?", ps -> {
                ps.setString(1, key.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? readAchievement(rs) : null;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    public static @Nullable StatData getStatByKey(@NotNull QueryExecutor queryExecutor, @NotNull Key key) {
        try {
            return queryExecutor.query(STAT_SELECT + " WHERE `key` = ?", ps -> {
                ps.setString(1, key.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? readStat(rs) : null;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    public static @NotNull Set<StatData> getAllStats(@NotNull QueryExecutor queryExecutor) {
        try {
            return queryExecutor.query(STAT_SELECT, ps -> {
                try (ResultSet rs = ps.executeQuery()) {
                    Set<StatData> set = new HashSet<>();
                    while (rs.next()) {
                        set.add(readStat(rs));
                    }
                    return set;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Returns the keys of achievements that refer to the stat.
     * @param queryExecutor the query executor
     * @param statKey the stat key
     * @return the achievement keys
     */
    @Contract(pure = true)
    public static @NotNull List<Key> getAchievementKeysByStat(@NotNull QueryExecutor queryExecutor, @NotNull Key statKey) {
        try {
            return queryExecutor.query("SELECT a.`key` FROM `achievements` a JOIN `stats` s ON s.`id` = a.`stat_id` " +
                    "WHERE s.`key` = ? ORDER BY a.`key`", ps -> {
                ps.setString(1, statKey.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    List<Key> list = new ArrayList<>();
                    while (rs.next()) {
                        list.add(Key.key(rs.getString(1)));
                    }
                    return list;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    @NotNull
    public static PlayerData getPlayerById(@NotNull QueryExecutor queryExecutor, @NotNull UUID id) {
        try {
            return queryExecutor.query("SELECT `name` FROM `players` WHERE `id` = ? LIMIT 1", ps -> {
                ps.setString(1, id.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return new PlayerData(id, rs.getString("name"));
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    @NotNull
    public static Set<PlayerData> getPlayerByName(@NotNull QueryExecutor queryExecutor, @NotNull String name) {
        try {
            return queryExecutor.query("SELECT `id`, `name` FROM `players` WHERE `name` = ?", ps -> {
                ps.setString(1, name);
                try (ResultSet rs = ps.executeQuery()) {
                    Set<PlayerData> set = new HashSet<>();
                    while (rs.next()) {
                        set.add(new PlayerData(UUID.fromString(rs.getString("id")), rs.getString("name")));
                    }
                    return set;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    @NotNull
    public static Set<PlayerData> getAllPlayers(@NotNull QueryExecutor queryExecutor) {
        try {
            return queryExecutor.query("SELECT `id`, `name` FROM `players`", ps -> {
                try (ResultSet rs = ps.executeQuery()) {
                    Set<PlayerData> set = new HashSet<>();
                    while (rs.next()) {
                        set.add(new PlayerData(UUID.fromString(rs.getString("id")), rs.getString("name")));
                    }
                    return set;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    @NotNull
    public static Set<AchievementData> getAllAchievements(@NotNull QueryExecutor queryExecutor) {
        try {
            return queryExecutor.query(ACHIEVEMENT_SELECT, ps -> {
                try (ResultSet rs = ps.executeQuery()) {
                    Set<AchievementData> set = new HashSet<>();
                    while (rs.next()) {
                        set.add(readAchievement(rs));
                    }
                    return set;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    @NotNull
    public static Set<AchievementTranslationData> getAllTranslations(@NotNull QueryExecutor queryExecutor) {
        try {
            return queryExecutor.query("SELECT `achievement_translations`.*, `achievements`.`key` FROM `achievement_translations` " +
                    "LEFT JOIN `achievements` ON `achievement_translations`.`id` = `achievements`.`id`", ps -> {
                try (ResultSet rs = ps.executeQuery()) {
                    Set<AchievementTranslationData> set = new HashSet<>();
                    while (rs.next()) {
                        AchievementTranslationData data = new AchievementTranslationData(
                                rs.getLong("id"),
                                Key.key(rs.getString("key")),
                                rs.getString("lang"),
                                rs.getString("name"),
                                rs.getString("description")
                        );
                        set.add(data);
                    }
                    return set;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Returns the stat values of a player stored in the database, keyed by stat key.
     * @param queryExecutor the query executor
     * @param uuid the player uuid
     * @return the stat values
     */
    @Contract(pure = true)
    public static @NotNull Map<Key, Long> getPlayerStats(@NotNull QueryExecutor queryExecutor, @NotNull UUID uuid) {
        try {
            return queryExecutor.query("SELECT s.`key`, ps.`value` FROM `player_stats` ps " +
                    "JOIN `stats` s ON s.`id` = ps.`stat_id` WHERE ps.`player_id` = ?", ps -> {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    Map<Key, Long> map = new HashMap<>();
                    while (rs.next()) {
                        map.put(Key.key(rs.getString(1)), rs.getLong(2));
                    }
                    return map;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Returns the keys of achievements unlocked by a player.
     * @param queryExecutor the query executor
     * @param uuid the player uuid
     * @return the achievement keys
     */
    @Contract(pure = true)
    public static @NotNull Set<Key> getPlayerUnlocks(@NotNull QueryExecutor queryExecutor, @NotNull UUID uuid) {
        try {
            return queryExecutor.query("SELECT a.`key` FROM `player_unlocks` pu " +
                    "JOIN `achievements` a ON a.`id` = pu.`achievement_id` WHERE pu.`player_id` = ?", ps -> {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    Set<Key> set = new HashSet<>();
                    while (rs.next()) {
                        set.add(Key.key(rs.getString(1)));
                    }
                    return set;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    public static @NotNull PlayerProgress getPlayerProgress(@NotNull QueryExecutor queryExecutor, @NotNull UUID uuid) {
        return new PlayerProgress(uuid, getPlayerStats(queryExecutor, uuid), getPlayerUnlocks(queryExecutor, uuid));
    }

    @Contract(pure = true)
    public static @NotNull Set<@NotNull AchievementData> getChildAchievements(@NotNull QueryExecutor queryExecutor, @NotNull Key key) {
        try {
            return queryExecutor.query(ACHIEVEMENT_SELECT + " WHERE a.`key` LIKE ?", ps -> {
                ps.setString(1, key + "/%%");
                try (ResultSet rs = ps.executeQuery()) {
                    Set<AchievementData> set = new HashSet<>();
                    while (rs.next()) {
                        set.add(readAchievement(rs));
                    }
                    return set;
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    public static int getPlayerCount(@NotNull QueryExecutor queryExecutor) {
        try {
            return queryExecutor.query("SELECT COUNT(*) FROM `players`", ps -> {
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt(1);
                    } else {
                        return 0;
                    }
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    public static int getUnlockedPlayerCount(@NotNull QueryExecutor queryExecutor, long achievementId) {
        try {
            return queryExecutor.query("SELECT COUNT(*) FROM `player_unlocks` WHERE `achievement_id` = ?", ps -> {
                ps.setLong(1, achievementId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt(1);
                    } else {
                        return 0;
                    }
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    @Contract(pure = true)
    public static @NotNull List<Map.Entry<Key, Long>> getUnlockedPlayerCounts(@NotNull QueryExecutor queryExecutor) {
        List<Map.Entry<Key, Long>> list = new ArrayList<>();
        try {
            queryExecutor.queryVoid("SELECT a.`key`, COUNT(*) FROM `player_unlocks` pu " +
                    "JOIN `achievements` a ON a.`id` = pu.`achievement_id` GROUP BY a.`id`, a.`key`", ps -> {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        list.add(new AbstractMap.SimpleImmutableEntry<>(Key.key(rs.getString(1)), rs.getLong(2)));
                    }
                }
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return list;
    }
}
