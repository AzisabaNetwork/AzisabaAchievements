package net.azisaba.azisabaachievements.spigot.plugin;

import net.azisaba.azisabaachievements.api.AzisabaAchievementsProviderSetter;
import net.azisaba.azisabaachievements.api.Side;
import net.azisaba.azisabaachievements.api.achievement.StatProvider;
import net.azisaba.azisabaachievements.api.network.PacketListener;
import net.azisaba.azisabaachievements.api.network.PacketRegistry;
import net.azisaba.azisabaachievements.api.network.PacketRegistryPair;
import net.azisaba.azisabaachievements.common.message.Messages;
import net.azisaba.azisabaachievements.common.network.PacketRegistryImpl;
import net.azisaba.azisabaachievements.common.redis.JedisBox;
import net.azisaba.azisabaachievements.spigot.SpigotAzisabaAchievements;
import net.azisaba.azisabaachievements.spigot.achievement.DatabaseStatProvider;
import net.azisaba.azisabaachievements.spigot.achievement.ProgressSynchronizer;
import net.azisaba.azisabaachievements.spigot.command.AzisabaAchievementsCommand;
import net.azisaba.azisabaachievements.spigot.data.AchievementDataCache;
import net.azisaba.azisabaachievements.spigot.gui.AchievementListScreen;
import net.azisaba.azisabaachievements.spigot.gui.AchievementsMainScreen;
import net.azisaba.azisabaachievements.spigot.gui.MainMenuConfig;
import net.azisaba.azisabaachievements.spigot.listener.AchievementUnlockedListener;
import net.azisaba.azisabaachievements.spigot.listener.PlayerJoinListener;
import net.azisaba.azisabaachievements.spigot.network.ProxyRequests;
import net.azisaba.azisabaachievements.spigot.network.SpigotPacketListener;
import net.azisaba.azisabaachievements.spigot.reward.RewardDeliveryExecutor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class SpigotPlugin extends JavaPlugin implements PacketRegistryPair {
    private final PacketRegistry clientRegistry = new PacketRegistryImpl();
    private final PacketRegistry serverRegistry = new PacketRegistryImpl();
    private final PacketListener packetListener = new SpigotPacketListener(this);
    private PluginConfig pluginConfig;
    private JedisBox jedisBox;
    private AchievementDataCache achievementDataCache;
    private ProgressSynchronizer progressSynchronizer;
    private ProxyRequests proxyRequests;
    private DatabaseStatProvider databaseStatProvider;
    private RewardDeliveryExecutor rewardDeliveryExecutor;

    public SpigotPlugin() {
        clientRegistry.registerCommonPackets();
        clientRegistry.registerServerBoundPackets();
        serverRegistry.registerCommonPackets();
        serverRegistry.registerProxyBoundPackets();
    }

    @Override
    public void onLoad() {
        initialize();
    }

    // Some plugin loaders (e.g. PlugManX on Paper) call onEnable without calling onLoad first.
    private void initialize() {
        if (jedisBox != null) {
            return;
        }
        try {
            Messages.load();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        saveDefaultConfig();
        pluginConfig = new PluginConfig(getConfig());
        reloadGuiConfig();
        if ("default".equals(pluginConfig.rewardServerId)) {
            getLogger().warning("rewards.server-id is using the default value; configure a logical server id before enabling rewards.");
        }
        jedisBox = createJedisBox();
        achievementDataCache = new AchievementDataCache(jedisBox.getPubSubHandler());
        proxyRequests = new ProxyRequests(jedisBox.getPubSubHandler());
        progressSynchronizer = new ProgressSynchronizer(this);
        databaseStatProvider = new DatabaseStatProvider(proxyRequests);
        rewardDeliveryExecutor = new RewardDeliveryExecutor(this);
        AzisabaAchievementsProviderSetter.setInstance(new SpigotAzisabaAchievements(this));
    }

    @Override
    public void onEnable() {
        initialize();
        getLogger().info("Performing initial data load...");
        long start = System.currentTimeMillis();
        try {
            achievementDataCache.requestRefresh().get(3, TimeUnit.MINUTES);
        } catch (InterruptedException | ExecutionException | TimeoutException e) {
            throw new RuntimeException("Failed to fetch data", e);
        }
        getLogger().info("Initial data load completed in " + (System.currentTimeMillis() - start) + " ms.");
        // fallback provider; any external provider registered with a higher priority takes precedence
        Bukkit.getServicesManager().register(StatProvider.class, databaseStatProvider, this, ServicePriority.Lowest);
        Bukkit.getPluginManager().registerEvents(new PlayerJoinListener(this), this);
        Bukkit.getPluginManager().registerEvents(new AchievementUnlockedListener(this), this);
        Bukkit.getPluginManager().registerEvents(new AchievementsMainScreen.EventListener(), this);
        Bukkit.getPluginManager().registerEvents(new AchievementListScreen.EventListener(), this);
        Objects.requireNonNull(Bukkit.getPluginCommand("azisabaachievements"))
                .setExecutor(new AzisabaAchievementsCommand(this));
    }

    @Override
    public void onDisable() {
        if (jedisBox != null) {
            jedisBox.close();
            jedisBox = null;
        }
    }

    /**
     * (Re)loads gui.yml, creating it from the bundled default when missing.
     * @throws IllegalArgumentException if the file is invalid (the previous layout is kept)
     */
    public void reloadGuiConfig() {
        File file = new File(getDataFolder(), "gui.yml");
        if (!file.exists()) {
            saveResource("gui.yml", false);
        }
        MainMenuConfig.set(MainMenuConfig.load(YamlConfiguration.loadConfiguration(file), getLogger()));
    }

    @Contract(" -> new")
    private @NotNull JedisBox createJedisBox() {
        return new JedisBox(
                Side.SERVER,
                net.azisaba.azisabaachievements.api.Logger.createFromJavaLogger(getLogger()),
                packetListener,
                this,
                getPluginConfig().redisHost,
                getPluginConfig().redisPort,
                getPluginConfig().redisUsername,
                getPluginConfig().redisPassword
        );
    }

    @NotNull
    public PluginConfig getPluginConfig() {
        return Objects.requireNonNull(pluginConfig, "PluginConfig is not loaded");
    }

    @NotNull
    public JedisBox getJedisBox() {
        return Objects.requireNonNull(jedisBox, "jedisBox is not initialized");
    }

    @NotNull
    public AchievementDataCache getAchievementDataCache() {
        return Objects.requireNonNull(achievementDataCache, "AchievementDataCache is not initialized");
    }

    @NotNull
    public ProgressSynchronizer getProgressSynchronizer() {
        return Objects.requireNonNull(progressSynchronizer, "ProgressSynchronizer is not initialized");
    }

    @NotNull
    public ProxyRequests getProxyRequests() {
        return Objects.requireNonNull(proxyRequests, "ProxyRequests is not initialized");
    }

    @NotNull
    public DatabaseStatProvider getDatabaseStatProvider() {
        return Objects.requireNonNull(databaseStatProvider, "DatabaseStatProvider is not initialized");
    }

    @NotNull
    public RewardDeliveryExecutor getRewardDeliveryExecutor() {
        return Objects.requireNonNull(rewardDeliveryExecutor, "RewardDeliveryExecutor is not initialized");
    }

    @NotNull
    @Override
    public PacketRegistry getClientRegistry() {
        return clientRegistry;
    }

    @NotNull
    @Override
    public PacketRegistry getServerRegistry() {
        return serverRegistry;
    }
}
