package net.azisaba.azisabaachievements.velocity.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.velocitypowered.api.command.CommandSource;
import net.azisaba.azisabaachievements.api.AzisabaAchievementsProvider;
import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementHideFlags;
import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.api.network.packet.PacketServerPlayerUpdated;
import net.azisaba.azisabaachievements.api.util.MagicConstantBitField;
import net.azisaba.azisabaachievements.common.data.PlayerData;
import net.azisaba.azisabaachievements.common.sql.DataProvider;
import net.azisaba.azisabaachievements.common.sql.DatabaseManager;
import net.azisaba.azisabaachievements.common.sql.ProgressStore;
import net.azisaba.azisabaachievements.common.util.PeriodFormat;
import net.azisaba.azisabaachievements.velocity.achievement.VelocityAchievementManager;
import net.azisaba.azisabaachievements.velocity.reward.RewardService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.jetbrains.annotations.NotNull;

import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;

public class AchievementsCommand extends AbstractCommand {
    private final DatabaseManager queryExecutor;
    private final RewardService rewardService;
    private final ZoneId timezone;

    public AchievementsCommand(@NotNull DatabaseManager queryExecutor, @NotNull RewardService rewardService, @NotNull ZoneId timezone) {
        this.queryExecutor = queryExecutor;
        this.rewardService = rewardService;
        this.timezone = timezone;
    }

    @Override
    protected @NotNull LiteralArgumentBuilder<CommandSource> createBuilder() {
        return literal('v' + "achievements")
                .requires(source -> source.hasPermission("azisabaachievements.command.vachievements"))
                .then(literal("achievement")
                        .then(argument("key", StringArgumentType.string())
                                .suggests(suggestAllAchievementKey(queryExecutor))
                                .then(literal("delete")
                                        .executes(ctx -> deleteAchievement(ctx.getSource(), ExtraArgType.getKey(ctx, "key")))
                                )
                                .then(literal("info")
                                        .executes(ctx -> showAchievementInfo(ctx.getSource(), ExtraArgType.getKey(ctx, "key")))
                                )
                                .then(literal("set")
                                        .then(literal("stat")
                                                .then(literal("none")
                                                        .executes(ctx -> setAchievementStat(ctx.getSource(), ExtraArgType.getKey(ctx, "key"), null, 0))
                                                )
                                                .then(argument("stat", StringArgumentType.string())
                                                        .suggests(suggestStatKey(queryExecutor))
                                                        .executes(ctx -> setAchievementStat(ctx.getSource(), ExtraArgType.getKey(ctx, "key"), ExtraArgType.getKey(ctx, "stat"), 1))
                                                        .then(argument("threshold", LongArgumentType.longArg())
                                                                .executes(ctx -> setAchievementStat(
                                                                        ctx.getSource(),
                                                                        ExtraArgType.getKey(ctx, "key"),
                                                                        ExtraArgType.getKey(ctx, "stat"),
                                                                        LongArgumentType.getLong(ctx, "threshold")))
                                                        )
                                                )
                                        )
                                        .then(literal("hidden")
                                                .then(argument("flag", StringArgumentType.word())
                                                        .suggests((source, builder) -> suggest(Arrays.stream(AchievementHideFlags.values()).map(Enum::name).map(String::toLowerCase), builder))
                                                        .executes(ctx -> setHidden(ctx.getSource(), ExtraArgType.getKey(ctx, "key"), ExtraArgType.getEnum(ctx, "flag", AchievementHideFlags.class)))
                                                )
                                        )
                                )
                                .then(literal("flags")
                                        .then(literal("info")
                                                .executes(ctx -> showFlagsInfo(ctx.getSource(), ExtraArgType.getKey(ctx, "key")))
                                        )
                                        .then(literal("add")
                                                .then(argument("flag", StringArgumentType.word())
                                                        .suggests((source, builder) -> suggest(MagicConstantBitField.getNames(AchievementFlags.class).stream().map(String::toLowerCase), builder))
                                                        .executes(ctx -> addFlag(ctx.getSource(), ExtraArgType.getKey(ctx, "key"), ExtraArgType.getMagicConstant(ctx, "flag", AchievementFlags.class)))
                                                )
                                        )
                                        .then(literal("remove")
                                                .then(argument("flag", StringArgumentType.word())
                                                        .suggests((source, builder) -> suggest(MagicConstantBitField.getNames(AchievementFlags.class).stream().map(String::toLowerCase), builder))
                                                        .executes(ctx -> removeFlag(ctx.getSource(), ExtraArgType.getKey(ctx, "key"), ExtraArgType.getMagicConstant(ctx, "flag", AchievementFlags.class)))
                                                )
                                        )
                                )
                                .then(literal("reward")
                                        .then(literal("list")
                                                .executes(ctx -> listRewards(ctx.getSource(), ExtraArgType.getKey(ctx, "key")))
                                        )
                                        .then(literal("add")
                                                .then(argument("targets", StringArgumentType.word())
                                                        .then(argument("command", StringArgumentType.greedyString())
                                                                .executes(ctx -> addReward(
                                                                        ctx.getSource(),
                                                                        ExtraArgType.getKey(ctx, "key"),
                                                                        getString(ctx, "targets"),
                                                                        getString(ctx, "command")))
                                                        )
                                                )
                                        )
                                        .then(literal("remove")
                                                .then(argument("reward-id", LongArgumentType.longArg(1))
                                                        .executes(ctx -> removeReward(
                                                                ctx.getSource(),
                                                                LongArgumentType.getLong(ctx, "reward-id")))
                                                )
                                        )
                                        .then(literal("set-enabled")
                                                .then(argument("reward-id", LongArgumentType.longArg(1))
                                                        .then(argument("enabled", BoolArgumentType.bool())
                                                                .executes(ctx -> setRewardEnabled(
                                                                        ctx.getSource(),
                                                                        LongArgumentType.getLong(ctx, "reward-id"),
                                                                        BoolArgumentType.getBool(ctx, "enabled")))
                                                        )
                                                )
                                        )
                                        .then(literal("set-targets")
                                                .then(argument("reward-id", LongArgumentType.longArg(1))
                                                        .then(argument("targets", StringArgumentType.word())
                                                                .executes(ctx -> setRewardTargets(
                                                                        ctx.getSource(),
                                                                        LongArgumentType.getLong(ctx, "reward-id"),
                                                                        getString(ctx, "targets")))
                                                        )
                                                )
                                        )
                                )
                        )
                )
                .then(literal("stat")
                        .then(literal("list")
                                .executes(ctx -> listStats(ctx.getSource()))
                        )
                        .then(literal("create")
                                .then(argument("key", StringArgumentType.string())
                                        .then(argument("type", StringArgumentType.word())
                                                .suggests((source, builder) -> suggest(Arrays.stream(StatType.values()).map(Enum::name).map(String::toLowerCase), builder))
                                                .executes(ctx -> createStat(ctx.getSource(), ExtraArgType.getKey(ctx, "key"), ExtraArgType.getEnum(ctx, "type", StatType.class)))
                                        )
                                )
                        )
                        .then(literal("delete")
                                .then(argument("key", StringArgumentType.string())
                                        .suggests(suggestStatKey(queryExecutor))
                                        .executes(ctx -> deleteStat(ctx.getSource(), ExtraArgType.getKey(ctx, "key")))
                                )
                        )
                        .then(literal("info")
                                .then(argument("key", StringArgumentType.string())
                                        .suggests(suggestStatKey(queryExecutor))
                                        .executes(ctx -> showStatInfo(ctx.getSource(), ExtraArgType.getKey(ctx, "key")))
                                )
                        )
                        .then(literal("period")
                                .then(argument("key", StringArgumentType.string())
                                        .suggests(suggestStatKey(queryExecutor))
                                        .then(literal("set")
                                                .then(argument("range", StringArgumentType.greedyString())
                                                        .executes(ctx -> setStatPeriod(
                                                                ctx.getSource(),
                                                                ExtraArgType.getKey(ctx, "key"),
                                                                getString(ctx, "range")))
                                                )
                                        )
                                        .then(literal("clear")
                                                .executes(ctx -> clearStatPeriod(ctx.getSource(), ExtraArgType.getKey(ctx, "key")))
                                        )
                                )
                        )
                )
                .then(literal("player")
                        .then(argument("player", StringArgumentType.word())
                                .then(literal("info")
                                        .executes(ctx -> showPlayerInfo(ctx.getSource(), getString(ctx, "player")))
                                )
                                .then(literal("unlock")
                                        .then(argument("achievement", StringArgumentType.string())
                                                .suggests(suggestNonCategoryAchievementKey(queryExecutor))
                                                .executes(ctx -> unlockAchievement(ctx.getSource(), getString(ctx, "player"), ExtraArgType.getKey(ctx, "achievement")))
                                        )
                                )
                                .then(literal("revoke")
                                        .then(argument("achievement", StringArgumentType.string())
                                                .suggests(suggestNonCategoryAchievementKey(queryExecutor))
                                                .executes(ctx -> revokeAchievement(ctx.getSource(), getString(ctx, "player"), ExtraArgType.getKey(ctx, "achievement")))
                                        )
                                )
                        )
                )
                .then(literal("reward")
                        .then(literal("delivery")
                                .then(literal("list")
                                        .then(argument("player", StringArgumentType.word())
                                                .executes(ctx -> listDeliveries(
                                                        ctx.getSource(),
                                                        getString(ctx, "player")))
                                        )
                                )
                                .then(literal("requeue")
                                        .then(argument("delivery-id", LongArgumentType.longArg(1))
                                                .executes(ctx -> requeueDelivery(
                                                        ctx.getSource(),
                                                        LongArgumentType.getLong(ctx, "delivery-id")))
                                        )
                                )
                        )
                );
    }

    private int listStats(@NotNull CommandSource source) {
        List<StatData> stats = DataProvider.getAllStats(queryExecutor)
                .stream()
                .sorted(Comparator.comparing(stat -> stat.getKey().toString()))
                .collect(Collectors.toList());
        if (stats.isEmpty()) {
            source.sendMessage(Component.text("No stats registered", NamedTextColor.YELLOW));
        }
        for (StatData stat : stats) {
            source.sendMessage(Component.text(stat.getKey() + " ", NamedTextColor.GREEN)
                    .append(Component.text("(" + stat.getType().name().toLowerCase(Locale.ROOT) + ")", NamedTextColor.GRAY))
                    .append(Component.text(describePeriod(stat), NamedTextColor.YELLOW)));
        }
        return 1;
    }

    /**
     * Describes the period of a stat, e.g. {@code " [2026-12-01 00:00 ~ 2026-12-25 00:00 (Asia/Tokyo), active]"}.
     * Empty if the stat has no period.
     */
    private @NotNull String describePeriod(@NotNull StatData stat) {
        if (!stat.isLimited()) {
            return "";
        }
        return " [" + PeriodFormat.format(stat.getStartsAt(), timezone) + " ~ " + PeriodFormat.format(stat.getEndsAt(), timezone)
                + " (" + timezone.getId() + "), " + stat.getPeriodState(Instant.now()).name().toLowerCase(Locale.ROOT) + "]";
    }

    private int setStatPeriod(@NotNull CommandSource source, @NotNull Key key, @NotNull String range) {
        String[] args = range.trim().split("\\s+");
        if (args.length != 2) {
            source.sendMessage(Component.text("Usage: /vachievements stat period <key> set <start|-> <end|->", NamedTextColor.RED));
            source.sendMessage(Component.text("e.g. 2026-12-24T18:00 2026-12-26 (" + timezone.getId()
                    + " unless an offset such as +09:00 is given; the end is exclusive)", NamedTextColor.GRAY));
            return 0;
        }
        Instant startsAt;
        Instant endsAt;
        try {
            startsAt = PeriodFormat.parse(args[0], timezone);
            endsAt = PeriodFormat.parse(args[1], timezone);
        } catch (IllegalArgumentException e) {
            source.sendMessage(Component.text(e.getMessage(), NamedTextColor.RED));
            return 0;
        }
        if (startsAt == null && endsAt == null) {
            source.sendMessage(Component.text("Both sides are open; use /vachievements stat period " + key + " clear instead", NamedTextColor.RED));
            return 0;
        }
        return updateStatPeriod(source, key, startsAt, endsAt);
    }

    private int clearStatPeriod(@NotNull CommandSource source, @NotNull Key key) {
        return updateStatPeriod(source, key, null, null);
    }

    private int updateStatPeriod(@NotNull CommandSource source, @NotNull Key key, @Nullable Instant startsAt, @Nullable Instant endsAt) {
        StatData stat;
        try {
            stat = ProgressStore.setStatPeriod(queryExecutor, key, startsAt, endsAt);
        } catch (IllegalArgumentException e) {
            source.sendMessage(Component.text(e.getMessage(), NamedTextColor.RED));
            return 0;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        VelocityAchievementManager.sendServerData(queryExecutor);
        if (stat.isLimited()) {
            source.sendMessage(Component.text("Set the period of " + key + ":" + describePeriod(stat), NamedTextColor.GREEN));
        } else {
            source.sendMessage(Component.text("Removed the period of " + key, NamedTextColor.GREEN));
        }
        return 1;
    }

    private int createStat(@NotNull CommandSource source, @NotNull Key key, @NotNull StatType type) {
        try {
            ProgressStore.createStat(queryExecutor, key, type);
        } catch (SQLException e) {
            source.sendMessage(Component.text("Failed to create stat " + key + ": " + e.getMessage(), NamedTextColor.RED));
            return 0;
        }
        VelocityAchievementManager.sendServerData(queryExecutor);
        source.sendMessage(Component.text("Created stat " + key + " (" + type.name().toLowerCase(Locale.ROOT) + ")", NamedTextColor.GREEN));
        return 1;
    }

    private int deleteStat(@NotNull CommandSource source, @NotNull Key key) {
        try {
            ProgressStore.deleteStat(queryExecutor, key);
        } catch (IllegalArgumentException | IllegalStateException e) {
            source.sendMessage(Component.text(e.getMessage(), NamedTextColor.RED));
            return 0;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        VelocityAchievementManager.sendServerData(queryExecutor);
        source.sendMessage(Component.text("Deleted stat " + key + " and its values", NamedTextColor.GREEN));
        return 1;
    }

    private int showStatInfo(@NotNull CommandSource source, @NotNull Key key) {
        StatData stat = DataProvider.getStatByKey(queryExecutor, key);
        if (stat == null) {
            source.sendMessage(Component.text("Stat does not exist: " + key, NamedTextColor.RED));
            return 0;
        }
        List<Key> achievements = DataProvider.getAchievementKeysByStat(queryExecutor, key);
        source.sendMessage(Component.text(key + " (" + stat.getType().name().toLowerCase(Locale.ROOT) + ")", NamedTextColor.GREEN));
        if (stat.isLimited()) {
            source.sendMessage(Component.text("Period:" + describePeriod(stat), NamedTextColor.YELLOW));
        }
        source.sendMessage(Component.text("Referenced by " + achievements.size() + " achievement(s)", NamedTextColor.GRAY));
        for (Key achievement : achievements) {
            AchievementData data = DataProvider.getAchievementByKey(queryExecutor, achievement);
            String threshold = data == null || stat.getType() == StatType.FLAG ? "" : " threshold=" + data.getThreshold();
            source.sendMessage(Component.text("- " + achievement + threshold, NamedTextColor.GRAY));
        }
        return 1;
    }

    private int showAchievementInfo(@NotNull CommandSource source, @NotNull Key key) {
        AchievementData data = DataProvider.getAchievementByKey(queryExecutor, key);
        if (data == null) {
            return sendMessageMissingAchievement(source, key);
        }
        String condition;
        if (data.getStat() == null) {
            condition = "none (unlocked directly)";
        } else {
            StatData stat = DataProvider.getStatByKey(queryExecutor, data.getStat());
            condition = describeCondition(data, stat) + (stat == null ? "" : describePeriod(stat));
        }
        source.sendMessage(Component.text(key.toString(), NamedTextColor.GREEN));
        source.sendMessage(Component.text("Condition: " + condition, NamedTextColor.GRAY));
        source.sendMessage(Component.text("Point: " + data.getPoint() + ", hidden: " + data.getHidden().name().toLowerCase(Locale.ROOT)
                + ", flags: " + String.join(", ", data.getFlags()).toLowerCase(Locale.ROOT), NamedTextColor.GRAY));
        return 1;
    }

    private static @NotNull String describeCondition(@NotNull AchievementData data, @Nullable StatData stat) {
        if (stat == null) {
            return data.getStat() + " (missing stat)";
        }
        switch (stat.getType()) {
            case FLAG:
                return stat.getKey() + " is raised";
            case MIN:
                return stat.getKey() + " <= " + data.getThreshold();
            default:
                return stat.getKey() + " >= " + data.getThreshold();
        }
    }

    private int setAchievementStat(@NotNull CommandSource source, @NotNull Key key, @Nullable Key stat, long threshold) {
        try {
            ProgressStore.setAchievementStat(queryExecutor, key, stat, threshold);
        } catch (IllegalArgumentException e) {
            source.sendMessage(Component.text(e.getMessage(), NamedTextColor.RED));
            return 0;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        VelocityAchievementManager.sendServerData(queryExecutor);
        if (stat == null) {
            source.sendMessage(Component.text("Removed the stat of " + key + "; it can now only be unlocked directly", NamedTextColor.GREEN));
        } else {
            source.sendMessage(Component.text("Set the condition of " + key + " to " + stat + " (threshold " + threshold
                    + "). Players who meet it are unlocked at their next sync.", NamedTextColor.GREEN));
        }
        return 1;
    }

    private @Nullable PlayerData resolvePlayer(@NotNull CommandSource source, @NotNull String nameOrUuid) {
        try {
            UUID uuid = UUID.fromString(nameOrUuid);
            return new PlayerData(uuid, nameOrUuid);
        } catch (IllegalArgumentException ignored) {
        }
        Set<PlayerData> players = DataProvider.getPlayerByName(queryExecutor, nameOrUuid);
        if (players.isEmpty()) {
            sendMessageMissingPlayer(source, nameOrUuid);
            return null;
        }
        if (players.size() > 1) {
            source.sendMessage(Component.text("Multiple players are named " + nameOrUuid + "; use the UUID instead: "
                    + players.stream().map(p -> p.getId().toString()).collect(Collectors.joining(", ")), NamedTextColor.RED));
            return null;
        }
        return players.iterator().next();
    }

    private int showPlayerInfo(@NotNull CommandSource source, @NotNull String playerName) {
        PlayerData player = resolvePlayer(source, playerName);
        if (player == null) {
            return 0;
        }
        PlayerProgress progress = DataProvider.getPlayerProgress(queryExecutor, player.getId());
        source.sendMessage(Component.text(player.getName() + " (" + player.getId() + ")", NamedTextColor.GREEN));
        source.sendMessage(Component.text("Stats stored in the database (" + progress.getStats().size() + "):", NamedTextColor.GOLD));
        progress.getStats().entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Key::toString)))
                .forEach(e -> source.sendMessage(Component.text("- " + e.getKey() + " = " + e.getValue(), NamedTextColor.GRAY)));
        source.sendMessage(Component.text("Unlocked achievements (" + progress.getUnlocked().size() + "):", NamedTextColor.GOLD));
        progress.getUnlocked().stream()
                .map(Key::toString)
                .sorted()
                .forEach(k -> source.sendMessage(Component.text("- " + k, NamedTextColor.GRAY)));
        return 1;
    }

    private int unlockAchievement(@NotNull CommandSource source, @NotNull String playerName, @NotNull Key key) {
        PlayerData player = resolvePlayer(source, playerName);
        if (player == null) {
            return 0;
        }
        boolean unlocked;
        try {
            unlocked = AzisabaAchievementsProvider.get().getAchievementManager().unlockAchievement(player.getId(), key).join();
        } catch (CompletionException e) {
            source.sendMessage(Component.text("Failed to unlock " + key + ": " + e.getCause().getMessage(), NamedTextColor.RED));
            return 0;
        }
        if (unlocked) {
            source.sendMessage(Component.text("Unlocked " + key + " for " + player.getName(), NamedTextColor.GREEN));
        } else {
            source.sendMessage(Component.text(player.getName() + " has already unlocked " + key, NamedTextColor.YELLOW));
        }
        return 1;
    }

    private int revokeAchievement(@NotNull CommandSource source, @NotNull String playerName, @NotNull Key key) {
        PlayerData player = resolvePlayer(source, playerName);
        if (player == null) {
            return 0;
        }
        boolean revoked;
        try {
            revoked = ProgressStore.revokeAchievement(queryExecutor, player.getId(), key);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        if (!revoked) {
            source.sendMessage(Component.text(player.getName() + " has not unlocked " + key, NamedTextColor.YELLOW));
            return 0;
        }
        AzisabaAchievementsProvider.get().getPacketSender().sendPacket(new PacketServerPlayerUpdated(player.getId()));
        VelocityAchievementManager.sendServerData(queryExecutor);
        source.sendMessage(Component.text("Revoked " + key + " from " + player.getName()
                + ". If the stat condition is still met, it is unlocked again at the next sync.", NamedTextColor.GREEN));
        return 1;
    }

    private int listDeliveries(@NotNull CommandSource source, @NotNull String playerName) {
        try {
            java.util.List<String> deliveries = rewardService.listDeliveries(playerName);
            if (deliveries.isEmpty()) {
                source.sendMessage(Component.text("No reward deliveries found for " + playerName, NamedTextColor.YELLOW));
            } else {
                deliveries.forEach(row -> source.sendMessage(Component.text(row, NamedTextColor.GREEN)));
            }
            return 1;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private int requeueDelivery(@NotNull CommandSource source, long deliveryId) {
        try {
            rewardService.requeue(deliveryId);
            source.sendMessage(Component.text("Requeued reward delivery #" + deliveryId, NamedTextColor.GREEN));
            return 1;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private int listRewards(@NotNull CommandSource source, @NotNull Key key) {
        try {
            java.util.List<String> rewards = rewardService.listRewards(key);
            if (rewards.isEmpty()) {
                source.sendMessage(Component.text("No rewards configured for " + key, NamedTextColor.YELLOW));
            } else {
                rewards.forEach(row -> source.sendMessage(Component.text(row, NamedTextColor.GREEN)));
            }
            return 1;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private int addReward(
            @NotNull CommandSource source,
            @NotNull Key key,
            @NotNull String targets,
            @NotNull String command
    ) {
        try {
            long rewardId = rewardService.addReward(
                    key,
                    new RewardService.CollectionInput(RewardService.parseTargets(targets), command));
            source.sendMessage(Component.text("Added reward #" + rewardId + " to " + key, NamedTextColor.GREEN));
            return 1;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private int removeReward(@NotNull CommandSource source, long rewardId) {
        try {
            rewardService.removeReward(rewardId);
            source.sendMessage(Component.text("Removed reward #" + rewardId, NamedTextColor.GREEN));
            return 1;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private int setRewardEnabled(@NotNull CommandSource source, long rewardId, boolean enabled) {
        try {
            rewardService.setEnabled(rewardId, enabled);
            source.sendMessage(Component.text(
                    "Set reward #" + rewardId + " enabled=" + enabled,
                    NamedTextColor.GREEN));
            return 1;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private int setRewardTargets(
            @NotNull CommandSource source,
            long rewardId,
            @NotNull String targets
    ) {
        try {
            rewardService.setTargets(rewardId, RewardService.parseTargets(targets));
            source.sendMessage(Component.text("Updated targets for reward #" + rewardId, NamedTextColor.GREEN));
            return 1;
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }

    private int deleteAchievement(@NotNull CommandSource source, @NotNull Key key) {
        AzisabaAchievementsProvider.get().getAchievementManager().deleteAchievementBlocking(key);
        VelocityAchievementManager.sendServerData(queryExecutor);
        source.sendMessage(Component.text("Deleted achievement: " + key, NamedTextColor.GREEN));
        return 0;
    }

    private int setHidden(@NotNull CommandSource source, @NotNull Key key, @NotNull AchievementHideFlags flag) {
        if (DataProvider.getAchievementByKey(queryExecutor, key) == null) {
            return sendMessageMissingAchievement(source, key);
        }
        try {
            queryExecutor.queryVoid("UPDATE `achievements` SET `hidden` = ? WHERE `key` = ?", ps -> {
                ps.setByte(1, (byte) flag.ordinal());
                ps.setString(2, key.toString());
                ps.executeUpdate();
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        VelocityAchievementManager.sendServerData(queryExecutor);
        source.sendMessage(Component.text("Set hide flag of " + key + " to " + flag.name(), NamedTextColor.GREEN));
        return 0;
    }

    private int showFlagsInfo(@NotNull CommandSource source, @NotNull Key key) {
        AchievementData achievementData = DataProvider.getAchievementByKey(queryExecutor, key);
        if (achievementData == null) {
            return sendMessageMissingAchievement(source, key);
        }
        source.sendMessage(Component.text(key + " has following flags: ")
                .append(Component.text(String.join(", ", achievementData.getFlags()).toLowerCase(Locale.ROOT),  NamedTextColor.GREEN)));
        return 0;
    }

    private int removeFlag(@NotNull CommandSource source, @NotNull Key key, @NotNull MagicConstantBitField<AchievementFlags> flag) {
        AchievementData achievementData = DataProvider.getAchievementByKey(queryExecutor, key);
        if (achievementData == null) {
            return sendMessageMissingAchievement(source, key);
        }
        try {
            queryExecutor.queryVoid("UPDATE `achievements` SET `flags` = ? WHERE `key` = ?", ps -> {
                ps.setInt(1, achievementData.getFlags().andNotI(flag));
                ps.setString(2, key.toString());
                ps.executeUpdate();
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        VelocityAchievementManager.sendServerData(queryExecutor);
        source.sendMessage(Component.text("Removed flag " + flag.getNames() + " from " + key, NamedTextColor.GREEN));
        return 0;
    }

    private int addFlag(@NotNull CommandSource source, @NotNull Key key, @NotNull MagicConstantBitField<AchievementFlags> flag) {
        AchievementData achievementData = DataProvider.getAchievementByKey(queryExecutor, key);
        if (achievementData == null) {
            return sendMessageMissingAchievement(source, key);
        }
        try {
            queryExecutor.queryVoid("UPDATE `achievements` SET `flags` = ? WHERE `key` = ?", ps -> {
                ps.setInt(1, achievementData.getFlags().orI(flag));
                ps.setString(2, key.toString());
                ps.executeUpdate();
            });
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        VelocityAchievementManager.sendServerData(queryExecutor);
        source.sendMessage(Component.text("Added flag " + flag.getNames() + " to " + key, NamedTextColor.GREEN));
        return 0;
    }
}
