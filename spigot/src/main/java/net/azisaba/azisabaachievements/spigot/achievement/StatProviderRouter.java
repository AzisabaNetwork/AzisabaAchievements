package net.azisaba.azisabaachievements.spigot.achievement;

import net.azisaba.azisabaachievements.api.Key;
import net.azisaba.azisabaachievements.api.achievement.StatData;
import net.azisaba.azisabaachievements.api.achievement.StatProvider;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Chooses the {@link StatProvider} of each stat: the registered provider with the highest service priority whose
 * {@link StatProvider#provides(StatData)} returns true.
 */
public final class StatProviderRouter {
    private StatProviderRouter() {
        throw new AssertionError();
    }

    /**
     * Returns the registered providers, highest priority first.
     * @return the providers
     */
    public static @NotNull List<StatProvider> getProviders() {
        return Bukkit.getServicesManager().getRegistrations(StatProvider.class)
                .stream()
                .sorted(Comparator.comparing(RegisteredServiceProvider<StatProvider>::getPriority).reversed())
                .map(RegisteredServiceProvider::getProvider)
                .collect(Collectors.toList());
    }

    /**
     * Returns the provider that serves the stat.
     * @param stat the stat
     * @return the provider, or null if no provider serves the stat
     */
    public static @Nullable StatProvider getProvider(@NotNull StatData stat) {
        return getProvider(getProviders(), stat);
    }

    /**
     * Groups the stats by the provider that serves them. Stats that no provider serves are absent.
     * @param stats the stats
     * @return the stat keys keyed by provider, in priority order
     */
    public static @NotNull Map<StatProvider, Set<Key>> assign(@NotNull Collection<StatData> stats) {
        List<StatProvider> providers = getProviders();
        Map<StatProvider, Set<Key>> map = new LinkedHashMap<>();
        for (StatData stat : stats) {
            StatProvider provider = getProvider(providers, stat);
            if (provider != null) {
                map.computeIfAbsent(provider, p -> new LinkedHashSet<>()).add(stat.getKey());
            }
        }
        return map;
    }

    private static @Nullable StatProvider getProvider(@NotNull List<StatProvider> providers, @NotNull StatData stat) {
        for (StatProvider provider : providers) {
            if (provider.provides(stat)) {
                return provider;
            }
        }
        return null;
    }
}
