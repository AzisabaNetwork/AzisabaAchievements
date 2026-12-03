package net.azisaba.azisabaachievements.spigot.commands;

import net.azisaba.azisabaachievements.api.AzisabaAchievementsProvider;
import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.spigot.command.Command;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.intellij.lang.annotations.Subst;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class CommandCreate implements Command {
    private final AchievementDataCache achievementDataCache;

    public CommandCreate(@NotNull AchievementDataCache achievementDataCache) {
        this.achievementDataCache = achievementDataCache;
    }

    @Override
    public void execute(@NotNull CommandSender sender, @Subst("minecraft") @NotNull String @NotNull [] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: " + getFullUsage());
            return;
        }
        Key key = Key.key(args[0]);
        int point;
        Key stat = null;
        long threshold = 1;
        try {
            point = Integer.parseInt(args[1]);
            if (args.length >= 3) {
                @Subst("minecraft:foo") String statKey = args[2];
                stat = Key.key(statKey);
            }
            if (args.length >= 4) {
                threshold = Long.parseLong(args[3]);
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(ChatColor.RED + "Invalid number: " + e.getMessage());
            return;
        }
        AzisabaAchievementsProvider.get().getAchievementManager()
                .createAchievement(key, stat, threshold, point)
                .whenComplete((data, throwable) -> {
                    if (throwable != null) {
                        sender.sendMessage(ChatColor.RED + "Failed to create achievement: " + Command.errorMessage(throwable));
                        return;
                    }
                    sender.sendMessage(ChatColor.GREEN + "Successfully created achievement: " + data.getKey());
                });
    }

    @Override
    public @NotNull List<String> getSuggestions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length == 3) {
            return Command.suggestStatKey(achievementDataCache, args[2]);
        }
        return Command.super.getSuggestions(sender, args);
    }

    @Override
    public @NotNull String getName() {
        return "create";
    }

    @Override
    public @NotNull String getDescription() {
        return "Creates a new achievement. Without a stat, it can only be unlocked directly.";
    }

    @Override
    public @NotNull String getUsage() {
        return "<key> <point> [<stat> [threshold]]";
    }
}
