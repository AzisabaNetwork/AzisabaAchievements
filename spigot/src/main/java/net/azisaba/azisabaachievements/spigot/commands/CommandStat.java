package net.azisaba.azisabaachievements.spigot.commands;

import net.azisaba.azisabaachievements.api.AzisabaAchievementsProvider;
import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatOperation;
import net.azisaba.azisabaachievements.spigot.command.Command;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.intellij.lang.annotations.Subst;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

public class CommandStat implements Command {
    private final AchievementDataCache achievementDataCache;

    public CommandStat(@NotNull AchievementDataCache achievementDataCache) {
        this.achievementDataCache = achievementDataCache;
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 3) {
            sender.sendMessage(ChatColor.RED + "Usage: " + getFullUsage());
            return;
        }
        StatOperation operation;
        try {
            operation = StatOperation.valueOf(args[0].toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            sender.sendMessage(ChatColor.RED + "Unknown operation: " + args[0]);
            return;
        }
        UUID uuid = Command.resolvePlayer(sender, args[1]);
        if (uuid == null) {
            return;
        }
        @Subst("minecraft:foo") String statKey = args[2];
        Key stat = Key.key(statKey);
        long value = 0;
        if (operation != StatOperation.RESET) {
            if (args.length < 4) {
                sender.sendMessage(ChatColor.RED + "Usage: " + getFullUsage());
                return;
            }
            try {
                value = Long.parseLong(args[3]);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Invalid number: " + args[3]);
                return;
            }
        }
        AzisabaAchievementsProvider.get().getAchievementManager().updateStat(uuid, stat, operation, value)
                .whenComplete((v, throwable) -> {
                    if (throwable != null) {
                        sender.sendMessage(ChatColor.RED + "Failed to update stat: " + Command.errorMessage(throwable));
                        return;
                    }
                    Long current = achievementDataCache.getPlayerProgress(uuid).getStat(stat);
                    sender.sendMessage(ChatColor.GREEN + "Updated " + stat + " of " + args[1] + ": "
                            + (current == null ? "(not recorded)" : String.format("%,d", current)));
                });
    }

    @Override
    public @NotNull List<String> getSuggestions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length == 1) {
            return Command.filter(Arrays.stream(StatOperation.values()).map(op -> op.name().toLowerCase(Locale.ROOT)), args[0])
                    .collect(Collectors.toList());
        }
        if (args.length == 2) {
            return Command.suggestPlayer(args[1]);
        }
        if (args.length == 3) {
            StatOperation operation;
            try {
                operation = StatOperation.valueOf(args[0].toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return Command.suggestStatKey(achievementDataCache, args[2]);
            }
            return Command.filter(
                    achievementDataCache.getStats().values().stream()
                            .filter(s -> operation.supports(s.getType()))
                            .map(StatData::getKey)
                            .map(String::valueOf),
                    args[2]).collect(Collectors.toList());
        }
        return Command.super.getSuggestions(sender, args);
    }

    @Override
    public @NotNull String getName() {
        return "stat";
    }

    @Override
    public @NotNull String getDescription() {
        return "Updates a stat of a player (add: counter, record: max/min/flag, set: any, reset: any).";
    }

    @Override
    public @NotNull String getUsage() {
        return "<add|record|set|reset> <player> <stat> [value]";
    }
}
