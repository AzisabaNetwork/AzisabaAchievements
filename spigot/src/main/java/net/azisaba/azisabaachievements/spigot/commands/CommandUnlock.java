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
import java.util.UUID;

public class CommandUnlock implements Command {
    private final AchievementDataCache achievementDataCache;

    public CommandUnlock(@NotNull AchievementDataCache achievementDataCache) {
        this.achievementDataCache = achievementDataCache;
    }

    @Override
    public void execute(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length < 2) {
            sender.sendMessage(ChatColor.RED + "Usage: " + getFullUsage());
            return;
        }
        UUID uuid = Command.resolvePlayer(sender, args[0]);
        if (uuid == null) {
            return;
        }
        @Subst("minecraft:foo") String achievementKey = args[1];
        Key key = Key.key(achievementKey);
        AzisabaAchievementsProvider.get().getAchievementManager().unlockAchievement(uuid, key)
                .whenComplete((unlocked, throwable) -> {
                    if (throwable != null) {
                        sender.sendMessage(ChatColor.RED + "Failed to unlock achievement: " + Command.errorMessage(throwable));
                        return;
                    }
                    if (unlocked) {
                        sender.sendMessage(ChatColor.GREEN + "Unlocked " + key + " for " + args[0]);
                    } else {
                        sender.sendMessage(ChatColor.YELLOW + args[0] + " has already unlocked " + key);
                    }
                });
    }

    @Override
    public @NotNull List<String> getSuggestions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        if (args.length == 1) {
            return Command.suggestPlayer(args[0]);
        }
        if (args.length == 2) {
            return Command.suggestNonCategoryAchievementKey(achievementDataCache, args[1]);
        }
        return Command.super.getSuggestions(sender, args);
    }

    @Override
    public @NotNull String getName() {
        return "unlock";
    }

    @Override
    public @NotNull String getDescription() {
        return "Unlocks an achievement directly, regardless of its stat condition.";
    }

    @Override
    public @NotNull String getUsage() {
        return "<player> <achievement key>";
    }
}
