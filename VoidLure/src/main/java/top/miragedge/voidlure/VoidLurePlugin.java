package top.miragedge.voidlure;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import top.miragedge.voidlure.config.VoidLureConfig;
import top.miragedge.voidlure.enchant.AchievementManager;
import top.miragedge.voidlure.enchant.BiomeLootManager;
import top.miragedge.voidlure.enchant.HeartfishAchievementListener;
import top.miragedge.voidlure.enchant.SpecialDropManager;
import top.miragedge.voidlure.enchant.VoidFishingEnhancer;
import top.miragedge.voidlure.enchant.XpManager;
import top.miragedge.voidlure.protection.CraftWhitelistListener;

/**
 * VoidLure v2 — EMF native DF enhancement layer.
 * <p>
 * Lifecycle:
 * <ol>
 *   <li>{@link #onEnable()}: save default config → init VoidLureConfig → create managers
 *       → register VoidFishingEnhancer listener</li>
 *   <li>{@link #onDisable()}: cleanup</li>
 * </ol>
 * <p>
 * Keeps getInstance() pattern and /voidlure reload command.
 */
public final class VoidLurePlugin extends JavaPlugin {

    private static VoidLurePlugin instance;

    private VoidLureConfig config;
    private VoidFishingEnhancer enhancer;
    private SpecialDropManager specialDropManager;
    private BiomeLootManager biomeLootManager;
    private XpManager xpManager;
    private AchievementManager achievementManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        instance = this;

        // 1. 配置层
        this.config = new VoidLureConfig(this);

        // 2. 管理器
        this.specialDropManager = new SpecialDropManager(config);
        this.biomeLootManager = new BiomeLootManager(config);
        this.xpManager = new XpManager(config);
        this.achievementManager = new AchievementManager(config);
        this.enhancer = new VoidFishingEnhancer(
                config, specialDropManager, biomeLootManager, xpManager, achievementManager);

        // 3. 注册事件监听器
        Bukkit.getPluginManager().registerEvents(this.enhancer, this);
        Bukkit.getPluginManager().registerEvents(new HeartfishAchievementListener(config), this);
        // 合成白名单：放行白名单材质的 EMF 鱼参与合成（HIGHEST 优先级，在 EMF 之后撤销取消）
        Bukkit.getPluginManager().registerEvents(new CraftWhitelistListener(config), this);

        getLogger().info("VoidLure v2 loaded — EMF native DF enhancement layer active");
    }

    @Override
    public void onDisable() {
        instance = null;
        getLogger().info("VoidLure v2 disabled");
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("voidlure")) return false;
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("voidlure.admin")) {
                sender.sendMessage("§c你没有权限执行此命令。");
                return true;
            }
            config.reload();
            sender.sendMessage("§a[VoidLure] 配置已重载。");
            getLogger().info("Config reloaded by " + sender.getName());
            return true;
        }
        sender.sendMessage("§7用法: /" + label + " reload");
        return true;
    }

    // ============================================================
    // Getters
    // ============================================================

    public static @NotNull VoidLurePlugin getInstance() { return instance; }

    public @NotNull VoidLureConfig getVoidLureConfig() { return config; }
    public @NotNull VoidFishingEnhancer getEnhancer() { return enhancer; }
    public @NotNull SpecialDropManager getSpecialDropManager() { return specialDropManager; }
    public @NotNull BiomeLootManager getBiomeLootManager() { return biomeLootManager; }
    public @NotNull XpManager getXpManager() { return xpManager; }
    public @NotNull AchievementManager getAchievementManager() { return achievementManager; }
}