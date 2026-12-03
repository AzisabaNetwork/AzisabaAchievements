package net.azisaba.azisabaachievements.spigot.command;

import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public interface Command {
    @Contract(pure = true)
    static @NotNull Stream<String> filter(@NotNull Stream<String> stream, @NotNull String str) {
        return stream.filter(s -> s.toLowerCase().startsWith(str.toLowerCase()));
    }

    @Contract(pure = true)
    static @NotNull List<String> suggestPlayer(@NotNull String str) {
        return filter(Bukkit.getOnlinePlayers().stream().map(Player::getName), str).collect(Collectors.toList());
    }

    @Contract(pure = true)
    static @NotNull List<String> suggestAllAchievementKey(@NotNull AchievementDataCache cache, @NotNull String str) {
        return filter(cache.getAchievements().keySet().stream().map(String::valueOf), str).collect(Collectors.toList());
    }

    @Contract(pure = true)
    static @NotNull List<String> suggestNonCategoryAchievementKey(@NotNull AchievementDataCache cache, @NotNull String str) {
        return filter(
                cache.getAchievements()
                        .entrySet()
                        .stream()
                        .filter(e -> !e.getValue().getData().getFlags().contains(AchievementFlags.CATEGORY))
                        .map(e -> e.getKey().toString()), str).collect(Collectors.toList());
    }

    @Contract(pure = true)
    static @NotNull List<String> suggestCategoryKey(@NotNull AchievementDataCache cache, @NotNull String str) {
        return filter(
                cache.getAchievements()
                        .entrySet()
                        .stream()
                        .filter(e -> e.getValue().getData().getFlags().contains(AchievementFlags.CATEGORY))
                        .map(e -> e.getKey().toString()), str).collect(Collectors.toList());
    }

    @Contract(pure = true)
    static @NotNull List<String> suggestStatKey(@NotNull AchievementDataCache cache, @NotNull String str) {
        return filter(cache.getStats().keySet().stream().map(String::valueOf), str).collect(Collectors.toList());
    }

    /**
     * Resolves an online player name or a UUID. Sends an error message if neither matches.
     * @param sender the command sender
     * @param nameOrUuid the online player name or UUID
     * @return the uuid, or null if not resolved
     */
    static @Nullable UUID resolvePlayer(@NotNull CommandSender sender, @NotNull String nameOrUuid) {
        Player player = Bukkit.getPlayerExact(nameOrUuid);
        if (player != null) {
            return player.getUniqueId();
        }
        try {
            return UUID.fromString(nameOrUuid);
        } catch (IllegalArgumentException e) {
            sender.sendMessage(ChatColor.RED + "Invalid player name or UUID: " + nameOrUuid);
            return null;
        }
    }

    /**
     * Unwraps the exception thrown by a future.
     */
    static @NotNull String errorMessage(@NotNull Throwable throwable) {
        Throwable cause = throwable;
        while (cause instanceof CompletionException && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    void execute(@NotNull CommandSender sender, @NotNull String @NotNull [] args) throws Exception;

    default @NotNull List<String> getSuggestions(@NotNull CommandSender sender, @NotNull String @NotNull [] args) {
        return Collections.emptyList();
    }

    @NotNull
    String getName();

    @NotNull
    String getDescription();

    @NotNull
    String getUsage();

    @NotNull
    default String getFullUsage() {
        return ("/azisabaachievements " + getName() + " " + getUsage()).trim();
    }
}
