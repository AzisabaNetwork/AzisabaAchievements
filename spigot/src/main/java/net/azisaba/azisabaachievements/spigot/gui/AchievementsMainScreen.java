package net.azisaba.azisabaachievements.spigot.gui;

import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.spigot.data.TranslatedAchievement;
import net.azisaba.azisabaachievements.spigot.message.SMessages;
import net.azisaba.azisabaachievements.spigot.util.PlayerUtil;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class AchievementsMainScreen extends Screen {
    private final Player player;
    private final List<TranslatedAchievement> achievements;
    private final ProgressView view;
    private final MainMenuConfig config;

    public AchievementsMainScreen(@NotNull Player player, @NotNull List<TranslatedAchievement> achievements, @NotNull ProgressView view) {
        this(player, achievements, view, MainMenuConfig.get());
    }

    private AchievementsMainScreen(@NotNull Player player, @NotNull List<TranslatedAchievement> achievements, @NotNull ProgressView view, @NotNull MainMenuConfig config) {
        super(null, config.rows * 9, SMessages.getFormattedMessage(player, "gui.achievementMainScreen.title"));
        this.player = player;
        this.config = config;
        this.achievements = achievements;
        this.view = view;
        initInventory();
    }

    private @NotNull Set<AchievementData> getUnlockedAchievements() {
        return achievements
                .stream()
                .map(TranslatedAchievement::getData)
                .filter(data -> !data.getFlags().contains(AchievementFlags.CATEGORY))
                .filter(view::isUnlocked)
                .collect(Collectors.toSet());
    }

    private @NotNull Set<AchievementData> getObtainableAchievements() {
        return achievements
                .stream()
                .map(TranslatedAchievement::getData)
                .filter(data -> !data.getFlags().contains(AchievementFlags.UNOBTAINABLE) && !data.getFlags().contains(AchievementFlags.CATEGORY))
                .collect(Collectors.toSet());
    }

    public void initInventory() {
        if (config.filler != null) {
            ItemStack filler = createItem(config.filler, 0, " ", null);
            for (int i = 0; i < inventory.getSize(); i++) {
                setItem(i, filler);
            }
        }
        for (MainMenuConfig.Button button : config.buttons) {
            setItem(button.slot, button.item, 0, button.getName(player), button.getLore(player));
        }
        if (config.playerHeadSlot < 0) {
            return;
        }
        Set<AchievementData> obtainable = getObtainableAchievements();
        Set<AchievementData> unlocked = getUnlockedAchievements();
        // obtainable + unlocked (may include unobtainable achievements)
        Set<AchievementData> all = Stream.concat(obtainable.stream(), unlocked.stream()).collect(Collectors.toSet());
        long allPoints = all.stream().mapToLong(AchievementData::getPoint).sum();
        long unlockedPoints = unlocked.stream().mapToLong(AchievementData::getPoint).sum();
        double unlockedPointsPercentage = (double) unlockedPoints / allPoints * 100;
        double unlockedPercentage = (double) unlocked.size() / all.size() * 100;

        ItemStack stack = createItem(Material.PLAYER_HEAD, 0, SMessages.getFormattedMessage(player, "gui.achievementMainScreen.player.title", PlayerUtil.getFullDisplayName(player)),
                Arrays.asList(SMessages.getFormattedMessage(player, "gui.achievementMainScreen.player.description",
                        unlockedPoints, allPoints, unlockedPointsPercentage, unlocked.size(), all.size(), unlockedPercentage).split("\n")));
        SkullMeta meta = (SkullMeta) stack.getItemMeta();
        assert meta != null;
        meta.setOwningPlayer(player);
        stack.setItemMeta(meta);
        setItem(config.playerHeadSlot, stack);
    }

    public static boolean filterHiddenAchievements(@NotNull AchievementData data, @NotNull ProgressView view) {
        switch (data.getHidden()) {
            case NEVER:
                return true;
            case UNLESS_PROGRESS:
                return view.hasProgress(data);
            case UNLESS_UNLOCKED:
                return view.isUnlocked(data);
            default:
                return false;
        }
    }

    @Contract(pure = true)
    public static int compareAchievementData(@NotNull ProgressView view, @NotNull AchievementData a, @NotNull AchievementData b) {
        boolean aCategory = a.getFlags().contains(AchievementFlags.CATEGORY);
        boolean bCategory = b.getFlags().contains(AchievementFlags.CATEGORY);
        if (aCategory != bCategory) {
            return aCategory ? -1 : 1;
        }
        boolean aUnlocked = view.isUnlocked(a);
        boolean bUnlocked = view.isUnlocked(b);
        if (aUnlocked != bUnlocked) {
            return aUnlocked ? -1 : 1;
        }
        int diffProgress = Double.compare(view.getCompletion(b), view.getCompletion(a));
        if (diffProgress != 0) {
            return diffProgress;
        }
        return a.getKey().toString().compareTo(b.getKey().toString());
    }

    public static class EventListener implements Listener {
        @EventHandler
        public void onInventoryDrag(InventoryDragEvent e) {
            if (e.getInventory().getHolder() instanceof AchievementsMainScreen) {
                e.setCancelled(true);
            }
        }

        @EventHandler
        public void onInventoryClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof AchievementsMainScreen)) {
                return;
            }
            e.setCancelled(true);
            if (e.getClickedInventory() == null || !(e.getClickedInventory().getHolder() instanceof AchievementsMainScreen)) {
                return;
            }
            AchievementsMainScreen screen = (AchievementsMainScreen) e.getInventory().getHolder();
            if (!e.getWhoClicked().equals(screen.player)) {
                // wrong player
                e.getWhoClicked().closeInventory();
                return;
            }
            if (e.getCurrentItem() == null) {
                return;
            }
            MainMenuConfig.Button button = screen.config.getButton(e.getSlot());
            if (button == null) {
                return;
            }
            Predicate<AchievementData> filter;
            switch (button.type) {
                case SEASONAL:
                    filter = data -> data.getFlags().contains(AchievementFlags.SEASONAL) &&
                            !data.getFlags().contains(AchievementFlags.UNOBTAINABLE);
                    break;
                case LEGACY:
                    filter = data -> data.getFlags().contains(AchievementFlags.UNOBTAINABLE);
                    break;
                case CATEGORY:
                default:
                    filter = data -> !data.getFlags().contains(AchievementFlags.SEASONAL) &&
                            !data.getFlags().contains(AchievementFlags.UNOBTAINABLE) &&
                            data.getKey().toString().startsWith("azisaba:" + button.category + '/');
                    break;
            }
            List<TranslatedAchievement> list =
                    screen.achievements
                            .stream()
                            .filter(achievement -> filter.test(achievement.getData()) &&
                                    filterHiddenAchievements(achievement.getData(), screen.view))
                            .sorted((a, b) -> compareAchievementData(screen.view, a.getData(), b.getData()))
                            .collect(Collectors.toList());
            String title = button.getName(screen.player);
            screen.player.openInventory(new AchievementListScreen(screen.inventory, screen.player, list, screen.view, title).getInventory());
        }
    }
}
