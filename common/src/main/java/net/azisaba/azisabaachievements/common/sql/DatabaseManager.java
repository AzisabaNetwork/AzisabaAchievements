package net.azisaba.azisabaachievements.common.sql;

import com.zaxxer.hikari.HikariDataSource;
import net.azisaba.azisabaachievements.common.util.QueryExecutor;
import net.azisaba.azisabaachievements.common.util.SQLThrowableConsumer;
import net.azisaba.azisabaachievements.common.util.SQLThrowableFunction;
import org.intellij.lang.annotations.Language;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseManager implements QueryExecutor {
    private final @NotNull HikariDataSource dataSource;

    public DatabaseManager(@NotNull HikariDataSource dataSource) throws SQLException {
        this.dataSource = dataSource;
        createTables();
    }

    @SuppressWarnings("SqlNoDataSourceInspection")
    private void createTables() throws SQLException {
        useStatement(statement -> {
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `players` (" +
                    "  `id` VARCHAR(36) NOT NULL," + // uuid
                    "  `name` VARCHAR(32) NOT NULL," + // username
                    "  PRIMARY KEY (`id`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `stats` (" +
                    "  `id` BIGINT NOT NULL AUTO_INCREMENT," + // internal id
                    "  `key` VARCHAR(255) NOT NULL UNIQUE," + // stat key
                    "  `type` VARCHAR(16) NOT NULL," + // see StatType
                    "  `starts_at` BIGINT NULL," + // epoch millis, inclusive; null if open
                    "  `ends_at` BIGINT NULL," + // epoch millis, exclusive; null if open
                    "  PRIMARY KEY (`id`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `achievements` (" +
                    "  `id` BIGINT NOT NULL AUTO_INCREMENT," + // internal id
                    "  `key` VARCHAR(255) NOT NULL UNIQUE," + // achievement key
                    "  `stat_id` BIGINT NULL," + // -> stats.id; null if the achievement is only unlocked directly
                    "  `threshold` BIGINT NOT NULL DEFAULT 0," + // compared with the stat value (see StatType)
                    "  `point` INT NOT NULL," + // achievement point
                    "  `hidden` TINYINT(1) NOT NULL DEFAULT 0," + // see AchievementHideFlags
                    "  `flags` INT NOT NULL DEFAULT 0," + // see AchievementFlags
                    "  PRIMARY KEY (`id`)," +
                    "  CONSTRAINT `achievements_stat_fk` FOREIGN KEY (`stat_id`) REFERENCES `stats` (`id`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `achievement_translations` (" +
                    "  `id` BIGINT NOT NULL," + // achievement id
                    "  `lang` VARCHAR(5) NOT NULL," + // language (Locale#getLanguage())
                    "  `name` VARCHAR(255) NOT NULL," + // achievement name
                    "  `description` VARCHAR(255) NOT NULL," + // achievement description
                    "  PRIMARY KEY (`id`, `lang`)," +
                    "  FOREIGN KEY (`id`) REFERENCES `achievements` (`id`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `player_stats` (" +
                    "  `player_id` VARCHAR(36) NOT NULL," + // -> players.id
                    "  `stat_id` BIGINT NOT NULL," + // -> stats.id
                    "  `value` BIGINT NOT NULL," + // a missing row means "not recorded"
                    "  `updated_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP," +
                    "  PRIMARY KEY (`player_id`, `stat_id`)," +
                    "  INDEX `player_stats_stat_idx` (`stat_id`)," +
                    "  FOREIGN KEY (`player_id`) REFERENCES `players` (`id`)," +
                    "  FOREIGN KEY (`stat_id`) REFERENCES `stats` (`id`) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `player_unlocks` (" +
                    "  `player_id` VARCHAR(36) NOT NULL," + // -> players.id
                    "  `achievement_id` BIGINT NOT NULL," + // -> achievements.id
                    "  `unlocked_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                    "  PRIMARY KEY (`player_id`, `achievement_id`)," +
                    "  INDEX `player_unlocks_achievement_idx` (`achievement_id`)," +
                    "  FOREIGN KEY (`player_id`) REFERENCES `players` (`id`)," +
                    "  FOREIGN KEY (`achievement_id`) REFERENCES `achievements` (`id`) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `achievement_rewards` (" +
                    "  `id` BIGINT NOT NULL AUTO_INCREMENT," +
                    "  `achievement_id` BIGINT NOT NULL," +
                    "  `command` TEXT NOT NULL," +
                    "  `execution_order` INT NOT NULL DEFAULT 0," +
                    "  `enabled` TINYINT(1) NOT NULL DEFAULT 1," +
                    "  PRIMARY KEY (`id`)," +
                    "  INDEX `achievement_rewards_achievement_idx` (`achievement_id`)," +
                    "  FOREIGN KEY (`achievement_id`) REFERENCES `achievements` (`id`) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `achievement_reward_targets` (" +
                    "  `reward_id` BIGINT NOT NULL," +
                    "  `server_id` VARCHAR(64) NOT NULL," +
                    "  PRIMARY KEY (`reward_id`, `server_id`)," +
                    "  FOREIGN KEY (`reward_id`) REFERENCES `achievement_rewards` (`id`) ON DELETE CASCADE" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `achievement_reward_deliveries` (" +
                    "  `id` BIGINT NOT NULL AUTO_INCREMENT," +
                    "  `reward_id` BIGINT NOT NULL," +
                    "  `player_id` VARCHAR(36) NOT NULL," +
                    "  `achievement_key` VARCHAR(255) NOT NULL," +
                    "  `target_server` VARCHAR(64) NOT NULL," +
                    "  `command` TEXT NOT NULL," +
                    "  `status` ENUM('PENDING', 'CLAIMED', 'SUCCEEDED', 'FAILED') NOT NULL DEFAULT 'PENDING'," +
                    "  `error` VARCHAR(1024) NULL," +
                    "  `created_at` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                    "  `claimed_at` TIMESTAMP NULL," +
                    "  `completed_at` TIMESTAMP NULL," +
                    "  PRIMARY KEY (`id`)," +
                    "  UNIQUE KEY `achievement_reward_delivery_unique` (`reward_id`, `player_id`, `target_server`)," +
                    "  INDEX `achievement_reward_delivery_pending` (`player_id`, `target_server`, `status`)" +
                    ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci");
        });
        migrateLegacyProgress();
        migrateStatPeriod();
    }

    /**
     * Adds the period columns to {@code stats} (2.1.0) and clears the removed {@code SEASONAL} achievement flag.
     */
    @SuppressWarnings("SqlNoDataSourceInspection")
    private void migrateStatPeriod() throws SQLException {
        use(connection -> {
            try (Statement statement = connection.createStatement()) {
                if (!hasColumn(connection, "stats", "starts_at")) {
                    statement.executeUpdate("ALTER TABLE `stats` " +
                            "ADD COLUMN `starts_at` BIGINT NULL AFTER `type`, " +
                            "ADD COLUMN `ends_at` BIGINT NULL AFTER `starts_at`");
                }
                statement.executeUpdate("UPDATE `achievements` SET `flags` = `flags` & ~4 WHERE (`flags` & 4) <> 0");
            }
        });
    }

    /**
     * Migrates the 1.x schema, where each achievement had its own counter in {@code player_achievements} and the
     * required count in {@code achievements.count}. Every non-category achievement gets a counter stat with the same
     * key (threshold = old count), the stored counts become stat values, and counts that reached the required count
     * become unlocks. Each step is idempotent, so a migration interrupted halfway is resumed on the next start.
     */
    @SuppressWarnings("SqlNoDataSourceInspection")
    private void migrateLegacyProgress() throws SQLException {
        use(connection -> {
            try (Statement statement = connection.createStatement()) {
                if (hasColumn(connection, "achievements", "count")) {
                    if (!hasColumn(connection, "achievements", "stat_id")) {
                        statement.executeUpdate("ALTER TABLE `achievements` " +
                                "ADD COLUMN `stat_id` BIGINT NULL AFTER `key`, " +
                                "ADD COLUMN `threshold` BIGINT NOT NULL DEFAULT 0 AFTER `stat_id`");
                    }
                    statement.executeUpdate("INSERT IGNORE INTO `stats` (`key`, `type`) " +
                            "SELECT `key`, 'COUNTER' FROM `achievements` WHERE (`flags` & 1) = 0");
                    statement.executeUpdate("UPDATE `achievements` a JOIN `stats` s ON s.`key` = a.`key` " +
                            "SET a.`stat_id` = s.`id`, a.`threshold` = a.`count` " +
                            "WHERE a.`stat_id` IS NULL AND (a.`flags` & 1) = 0");
                    if (hasTable(connection, "player_achievements")) {
                        statement.executeUpdate("INSERT IGNORE INTO `player_stats` (`player_id`, `stat_id`, `value`) " +
                                "SELECT pa.`player_id`, a.`stat_id`, pa.`count` FROM `player_achievements` pa " +
                                "JOIN `achievements` a ON a.`id` = pa.`achievement_id` " +
                                "WHERE a.`stat_id` IS NOT NULL AND pa.`count` <> 0");
                        statement.executeUpdate("INSERT IGNORE INTO `player_unlocks` (`player_id`, `achievement_id`) " +
                                "SELECT pa.`player_id`, pa.`achievement_id` FROM `player_achievements` pa " +
                                "JOIN `achievements` a ON a.`id` = pa.`achievement_id` " +
                                "WHERE (a.`flags` & 1) = 0 AND pa.`count` >= a.`count`");
                    }
                    statement.executeUpdate("ALTER TABLE `achievements` DROP COLUMN `count`, " +
                            "ADD CONSTRAINT `achievements_stat_fk` FOREIGN KEY (`stat_id`) REFERENCES `stats` (`id`)");
                }
                if (hasTable(connection, "player_achievements")) {
                    statement.executeUpdate("DROP TABLE `player_achievements`");
                }
            }
        });
    }

    private static boolean hasColumn(@NotNull Connection connection, @NotNull String table, @NotNull String column) throws SQLException {
        try (ResultSet rs = connection.getMetaData().getColumns(connection.getCatalog(), null, table, column)) {
            return rs.next();
        }
    }

    private static boolean hasTable(@NotNull Connection connection, @NotNull String table) throws SQLException {
        try (ResultSet rs = connection.getMetaData().getTables(connection.getCatalog(), null, table, new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    @NotNull
    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    @Contract(pure = true)
    public <R> R use(@NotNull SQLThrowableFunction<Connection, R> action) throws SQLException {
        try (Connection connection = getConnection()) {
            return action.apply(connection);
        }
    }

    @Contract(pure = true)
    public void use(@NotNull SQLThrowableConsumer<Connection> action) throws SQLException {
        try (Connection connection = getConnection()) {
            action.accept(connection);
        }
    }

    public void queryVoid(@Language("SQL") @NotNull String sql, @NotNull SQLThrowableConsumer<PreparedStatement> action) throws SQLException {
        use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                action.accept(statement);
            }
        });
    }

    @Contract
    @Override
    public <R> R query(@Language("SQL") @NotNull String sql, @NotNull SQLThrowableFunction<PreparedStatement, R> action) throws SQLException {
        return use(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                return action.apply(statement);
            }
        });
    }

    @Contract(pure = true)
    public void useStatement(@NotNull SQLThrowableConsumer<Statement> action) throws SQLException {
        use(connection -> {
            try (Statement statement = connection.createStatement()) {
                action.accept(statement);
            }
        });
    }

    /**
     * Closes the data source.
     */
    public void close() {
        dataSource.close();
    }
}
