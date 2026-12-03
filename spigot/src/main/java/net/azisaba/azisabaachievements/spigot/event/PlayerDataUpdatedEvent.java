package net.azisaba.azisabaachievements.spigot.event;

import net.azisaba.azisabaachievements.api.achievement.PlayerProgress;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

/**
 * Fired after the stats and unlocked achievements of a player are synced.
 */
public final class PlayerDataUpdatedEvent extends AsyncEvent {
    private static final HandlerList HANDLER_LIST = new HandlerList();
    private final PlayerProgress progress;

    public PlayerDataUpdatedEvent(@NotNull PlayerProgress progress) {
        this.progress = progress;
    }

    @Contract(pure = true)
    public @NotNull PlayerProgress getProgress() {
        return progress;
    }

    @Contract(pure = true)
    public static @NotNull HandlerList getHandlerList() {
        return HANDLER_LIST;
    }

    @Contract(pure = true)
    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLER_LIST;
    }
}
