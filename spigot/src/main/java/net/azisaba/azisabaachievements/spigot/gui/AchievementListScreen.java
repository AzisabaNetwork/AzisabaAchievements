package net.azisaba.azisabaachievements.spigot.gui;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.AchievementData;
import net.azisaba.azisabaachievements.api.achievement.AchievementFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementHideFlags;
import net.azisaba.azisabaachievements.api.achievement.AchievementTranslationData;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatPeriodState;
import net.azisaba.azisabaachievements.api.achievement.StatType;
import net.azisaba.azisabaachievements.common.util.PeriodFormat;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import net.azisaba.azisabaachievements.spigot.data.TranslatedAchievement;
import net.azisaba.azisabaachievements.spigot.event.AchievementListScreenClickEvent;
import net.azisaba.azisabaachievements.spigot.event.AchievementListScreenSetItemEvent;
import net.azisaba.azisabaachievements.spigot.message.SMessages;
import net.azisaba.azisabaachievements.spigot.plugin.SpigotPlugin;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public class AchievementListScreen extends Screen {
    private final Player player;
    private final List<TranslatedAchievement> achievements;
    private final ProgressView view;
    private final List<TranslatedAchievement> filteredAchievements;
    private final Map<Integer, Consumer<InventoryClickEvent>> eventHandlers = new HashMap<>();
    private final Map<Integer, TranslatedAchievement> slotAchievements = new HashMap<>();
    private int page = 1;

    public AchievementListScreen(@Nullable Inventory parent, @NotNull Player player, @NotNull List<TranslatedAchievement> achievements, @NotNull ProgressView view, @NotNull String title) {
        super(parent, 54, title);
        this.player = player;
        this.achievements = achievements;
        this.view = view;
        Key parentKey = findParent();
        if (parentKey == null) {
            filteredAchievements = Collections.emptyList();
        } else {
            filteredAchievements = achievements.stream()
                    .filter(data -> data.getData().getKey().parent().equals(parentKey))
                    .sorted((a, b) -> AchievementsMainScreen.compareAchievementData(view, a.getData(), b.getData()))
                    .collect(Collectors.toList());
        }
        refresh();
    }

    private @Nullable Key findParent() {
        if (achievements == null) {
            return null;
        }
        Key key = null;
        int slashes = Integer.MAX_VALUE;
        for (TranslatedAchievement achievement : achievements) {
            Key k = achievement.getData().getKey().parent();
            int s = k.path().split("/").length;
            if (s == 1) {
                return k;
            }
            if (s < slashes) {
                key = k;
                slashes = s;
            }
        }
        return key;
    }

    private void refresh() {
        eventHandlers.clear();
        slotAchievements.clear();
        for (int i = 0; i < 45; i++) {
            setItem(i, LIGHT_GRAY_PANE);
        }
        for (int i = 45; i < 54; i++) {
            setItem(i, BLACK_PANE);
        }
        setItem(49, Material.ARROW, 0, SMessages.getFormattedMessage(player, "gui.back"), null);
        int start = (page - 1) * 45;
        int end = Math.min(start + 45, filteredAchievements.size());
        for (int i = start; i < end; i++) {
            TranslatedAchievement achievement = filteredAchievements.get(i);
            AchievementData data = achievement.getData();
            boolean unlocked = view.isUnlocked(data);
            Material type;
            if (achievement.getData().getFlags().contains(AchievementFlags.CATEGORY)) {
                type = Material.CHEST;
                List<TranslatedAchievement> children =
                        achievements
                                .stream()
                                .filter(child -> child.getData().getKey().toString().startsWith(achievement.getData().getKey().toString() + '/'))
                                .sorted((a, b) -> AchievementsMainScreen.compareAchievementData(view, a.getData(), b.getData()))
                                .collect(Collectors.toList());
                eventHandlers.put(i - start, e -> {
                    AchievementTranslationData translationData = achievement.getTranslationForLocale(player.getLocale());
                    String title = translationData == null ? "?" : translationData.getName();
                    player.openInventory(new AchievementListScreen(inventory, player, children, view, title).getInventory());
                });
            } else if (unlocked) {
                type = Material.DIAMOND;
            } else if (view.hasProgress(data)) {
                type = Material.GOLD_INGOT;
            } else {
                type = Material.BONE;
            }
            ItemStack item = new ItemStack(type);
            item.setAmount(Math.max(1, Math.min(64, achievement.getData().getPoint())));
            ItemMeta meta = item.getItemMeta();
            AchievementTranslationData translationData = achievement.getTranslationForLocale(player.getLocale());
            List<String> lore;
            ChatColor color;
            if (unlocked) {
                color = ChatColor.GREEN;
            } else {
                color = ChatColor.RED;
            }
            if (translationData != null) {
                meta.setDisplayName(color + ChatColor.translateAlternateColorCodes('&', translationData.getName()));
                if (translationData.getDescription().isEmpty()) {
                    lore = new ArrayList<>();
                } else {
                    lore = new ArrayList<>(Arrays.asList(
                            ChatColor.translateAlternateColorCodes('&', translationData.getDescription()).split("\n")
                    ));
                }
            } else {
                meta.setDisplayName(color + achievement.getData().getKey().toString());
                lore = new ArrayList<>(Collections.singletonList(ChatColor.GRAY + "No description defined."));
            }
            if (!lore.isEmpty()) {
                lore.add("");
            }
            if (achievement.getData().getFlags().contains(AchievementFlags.CATEGORY)) {
                Set<AchievementData> children =
                        achievement.getData()
                                .getChildren()
                                .join()
                                .stream()
                                .filter(child -> !child.getFlags().contains(AchievementFlags.CATEGORY))
                                .filter(child -> view.isAvailable(child) || view.isUnlocked(child))
                                .collect(Collectors.toSet());
                Set<AchievementData> unlockedChildren = children.stream().filter(view::isUnlocked).collect(Collectors.toSet());
                long allPoints = children.stream().mapToLong(AchievementData::getPoint).sum();
                long unlockedPoints = unlockedChildren.stream().mapToLong(AchievementData::getPoint).sum();
                double unlockedPointsPercentage = (double) unlockedPoints / allPoints * 100;
                double unlockedPercentage = (double) unlockedChildren.size() / children.size() * 100;
                lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.category.points",
                        unlockedPoints, allPoints, unlockedPointsPercentage));
                lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.category.unlocked",
                        unlockedChildren.size(), children.size(), unlockedPercentage));
            } else {
                AchievementDataCache cache = SpigotPlugin.getPlugin(SpigotPlugin.class).getAchievementDataCache();
                double unlockedPercentage = (double) achievement.getUnlockedPlayers() / cache.getPlayerCount() * 100;
                lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.entry.unlocked_by",
                        unlockedPercentage));
                lore.add("");
                lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.entry.points",
                        achievement.getData().getPoint()));
                addProgressLore(lore, data, color);
                addPeriodLore(lore, data);
            }
            if (achievement.getData().getHidden() != AchievementHideFlags.NEVER) {
                lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.hidden"));
            }
            if (!achievement.getData().getFlags().contains(AchievementFlags.CATEGORY)) {
                lore.add("");
                if (unlocked) {
                    lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.unlocked"));
                } else {
                    lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.locked"));
                }
            }
            meta.setLore(lore);
            item.setItemMeta(meta);
            slotAchievements.put(i - start, achievement);
            new AchievementListScreenSetItemEvent(player, achievement, item).callEvent();
            setItem(i - start, item);
        }
        if (hasPreviousPage()) {
            ItemStack item = new ItemStack(Material.ARROW);
            setItem(45, item);
        }
        if (hasNextPage()) {
            ItemStack item = new ItemStack(Material.ARROW);
            setItem(53, item);
        }
    }

    private void addProgressLore(@NotNull List<String> lore, @NotNull AchievementData data, @NotNull ChatColor color) {
        StatType statType = view.getStatType(data);
        if (statType == null) {
            return;
        }
        Long value = view.getValue(data);
        switch (statType) {
            case COUNTER:
            case MAX:
                if (data.getThreshold() > 1) {
                    lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.entry.progress",
                            color, value == null ? 0L : value, data.getThreshold()));
                }
                break;
            case MIN:
                lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.entry.best",
                        color, value == null ? "-" : String.format("%,d", value), data.getThreshold()));
                break;
            default:
                break;
        }
    }

    private void addPeriodLore(@NotNull List<String> lore, @NotNull AchievementData data) {
        StatPeriodState state = view.getPeriodState(data);
        StatData stat = view.getStat(data);
        if (state == null || stat == null) {
            return;
        }
        ZoneId zone = SpigotPlugin.getPlugin(SpigotPlugin.class).getPluginConfig().timezone;
        switch (state) {
            case UPCOMING:
                lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.entry.period.upcoming",
                        PeriodFormat.format(stat.getStartsAt(), zone)));
                break;
            case ACTIVE:
                if (stat.getEndsAt() != null) {
                    lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.entry.period.active",
                            PeriodFormat.format(stat.getEndsAt(), zone),
                            formatRemaining(Duration.between(view.getNow(), stat.getEndsAt()))));
                }
                break;
            case ENDED:
                lore.add(SMessages.getFormattedMessage(player, "gui.achievementListScreen.entry.period.ended",
                        PeriodFormat.format(stat.getEndsAt(), zone)));
                break;
            default:
                break;
        }
    }

    private @NotNull String formatRemaining(@NotNull Duration remaining) {
        long minutes = Math.max(1, (remaining.getSeconds() + 59) / 60);
        long days = minutes / (60 * 24);
        long hours = minutes / 60 % 24;
        if (days > 0) {
            return SMessages.getFormattedMessage(player, "gui.duration.days", days, hours);
        }
        if (hours > 0) {
            return SMessages.getFormattedMessage(player, "gui.duration.hours", hours, minutes % 60);
        }
        return SMessages.getFormattedMessage(player, "gui.duration.minutes", minutes);
    }

    private boolean hasNextPage() {
        return page < filteredAchievements.size() / 45 + 1;
    }

    private boolean hasPreviousPage() {
        return page > 1;
    }

    public static class EventListener implements Listener {
        @EventHandler
        public void onDrag(InventoryClickEvent event) {
            if (event.getInventory().getHolder() instanceof AchievementListScreen) {
                event.setCancelled(true);
            }
        }

        @EventHandler
        public void onClick(InventoryClickEvent e) {
            if (!(e.getInventory().getHolder() instanceof AchievementListScreen)) {
                return;
            }
            e.setCancelled(true);
            if (e.getClickedInventory() == null || !(e.getClickedInventory().getHolder() instanceof AchievementListScreen)) {
                return;
            }
            AchievementListScreen screen = (AchievementListScreen) e.getInventory().getHolder();
            if (!e.getWhoClicked().equals(screen.player)) {
                // wrong player
                e.getWhoClicked().closeInventory();
                return;
            }
            ItemStack item = e.getCurrentItem();
            if (item == null) item = e.getCursor();
            if (item == null) return;
            TranslatedAchievement achievement = screen.slotAchievements.get(e.getSlot());
            if (achievement != null && new AchievementListScreenClickEvent(screen.player, achievement, item, e.getClick()).callEvent()) {
                return;
            }
            if (e.getSlot() >= 0 && e.getSlot() < 45 && screen.eventHandlers.containsKey(e.getSlot())) {
                Objects.requireNonNull(screen.eventHandlers.get(e.getSlot())).accept(e);
            }
            if (e.getSlot() == 49) {
                if (screen.getParent() != null) {
                    e.getWhoClicked().openInventory(screen.getParent());
                } else {
                    e.getWhoClicked().closeInventory();
                }
            }
            if (e.getSlot() == 45 && screen.hasPreviousPage()) {
                screen.page--;
                screen.refresh();
            } else if (e.getSlot() == 53 && screen.hasNextPage()) {
                screen.page++;
                screen.refresh();
            }
        }
    }
}
