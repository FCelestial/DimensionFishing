package org.evenmorefish.dimensionfishing;

import net.kyori.adventure.sound.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.evenmorefish.dimensionfishing.config.DimensionFishingConfigProvider;
import org.evenmorefish.dimensionfishing.util.ParticleFactory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * DimensionFishing 加载器（重构版）。
 * <p>
 * 重构内容：
 * <ul>
 *   <li>B1 根因：{@code TrackedHook.reel()} 时序修复——{@code invalidate()} 移至 {@code callEvent()} 之后，
 *       保证 EMF 原生 VoidFishingProcessor / LavaFishingProcessor 读取钩子位置时实体仍存活</li>
 *   <li>B7：桥接器整体移除——EMF v2.4.2 已原生监听 {@code VoidFishCaughtEvent} /
 *       {@code LavaFishCaughtEvent} 并发放鱼获，原桥接器 spawn COD + fire CAUGHT_FISH
 *       会与 EMF 原生处理产生双触发冲突，导致虚空/岩浆钓鱼失败</li>
 *   <li>B5 轻微：/dimensionfishing reload 命令支持运行时重载</li>
 * </ul>
 * <p>
 * 数据流：{@code TrackedHook.reel()} → {@code callEvent()} 触发 Lava/VoidFishCaughtEvent →
 * EMF 原生处理器（HIGHEST）直接发放鱼获 → {@code invalidate()} 销毁钩子。
 */
public class DimensionFishingLoader extends JavaPlugin implements DimensionFishingConfigProvider {

    private DimensionFishing dimensionFishing;
    private ParticleFactory lavaParticles;
    private ParticleFactory voidParticles;

    // 鱼竿 CMD 列表缓存（修复 P8：原先硬编码在 predicate 中）
    private Set<Integer> lavaRodCmds = new HashSet<>();
    private Set<Integer> voidRodCmds = new HashSet<>();

    // ============================================================
    // 生命周期
    // ============================================================

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // 先创建 DimensionFishing 单例（ParticleFactory 等上游代码在加载时会调用 getInstance().getLogger()）
        this.dimensionFishing = new DimensionFishing(this, this);
        this.dimensionFishing.load();
        // 单例已就绪，现在可以安全地加载粒子配置和鱼竿 CMD
        loadParticles();
        loadRodCmds();
        this.dimensionFishing.enable();
        // 桥接器已移除（B7）：虚空/岩浆钓鱼由 EMF v2.4.2 原生 VoidFishingProcessor /
        // LavaFishingProcessor 监听 Lava/VoidFishCaughtEvent 直接处理，无需本插件二次触发
        getLogger().info("DimensionFishing loaded successfully! (bridge removed, relies on EMF v2.4.2+ native processors)");
    }

    @Override
    public void onDisable() {
        if (this.dimensionFishing != null) {
            this.dimensionFishing.disable();
        }
    }

    // ============================================================
    // 修复 B5：/dimensionfishing reload 命令
    // ============================================================

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!command.getName().equalsIgnoreCase("dimensionfishing")) {
            return false;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("dimensionfishing.admin")) {
                sender.sendMessage("§c你没有权限执行此命令。");
                return true;
            }
            reloadConfig();
            loadParticles();
            loadRodCmds();
            sender.sendMessage("§a[DimensionFishing] 配置已重载。");
            getLogger().info("Config reloaded by " + sender.getName()
                + " - lava CMDs: " + lavaRodCmds + ", void CMDs: " + voidRodCmds);
            return true;
        }
        sender.sendMessage("§7用法: /" + label + " reload");
        return true;
    }

    // ============================================================
    // 配置加载
    // ============================================================

    private void loadParticles() {
        this.lavaParticles = loadParticleConfig("lava.lure-particles");
        this.voidParticles = loadParticleConfig("void.lure-particles");
    }

    /**
     * 从 config 读取鱼竿 CMD 列表并缓存为 Set。
     * <p>
     * 修复 P8：原先 predicate 硬编码 cmd == 204 || cmd == 205 等判断，
     * 现改为从 config.yml 的 rod.lava-cmds / rod.void-cmds 读取。
     * 如果配置缺失或为空，集合为空集，predicate 将始终返回 false
     * （即没有鱼竿能触发对应维度钓鱼，避免误触发）。
     */
    private void loadRodCmds() {
        this.lavaRodCmds = new HashSet<>(getConfig().getIntegerList("rod.lava-cmds"));
        this.voidRodCmds = new HashSet<>(getConfig().getIntegerList("rod.void-cmds"));
        getLogger().info("Loaded rod CMDs - lava: " + lavaRodCmds + ", void: " + voidRodCmds);
    }

    private ParticleFactory loadParticleConfig(String path) {
        List<Map<?, ?>> raw = getConfig().getMapList(path);
        if (raw.isEmpty()) {
            return new ParticleFactory(List.of());
        }
        @SuppressWarnings("unchecked")
        List<Map<?, ?>> converted = (List<Map<?, ?>>) (List<?>) raw;
        return new ParticleFactory(converted);
    }

    private Sound parseSound(String configValue, Sound.Source source, float defaultVol, float defaultPitch) {
        if (configValue == null || configValue.isEmpty()) {
            return null;
        }
        String[] parts = configValue.split(",");
        String soundName = parts[0].trim();
        float volume = parts.length > 1 ? Float.parseFloat(parts[1].trim()) : defaultVol;
        float pitch = parts.length > 2 ? Float.parseFloat(parts[2].trim()) : defaultPitch;
        try {
            return Sound.sound(org.bukkit.Sound.valueOf(soundName), source, volume, pitch);
        } catch (IllegalArgumentException e) {
            getLogger().warning("Invalid sound: " + soundName + ", using fallback");
            return null;
        }
    }

    // ============================================================
    // ConfigProvider 实现
    // ============================================================

    @Override public boolean isLavaEnabled() { return true; }
    @Override public boolean isVoidEnabled() { return true; }

    @Override
    public @NonNull List<String> getLavaAllowedWorlds() {
        return getConfig().getStringList("lava.allowed-worlds");
    }

    @Override
    public @NonNull List<String> getVoidAllowedWorlds() {
        return getConfig().getStringList("void.allowed-worlds");
    }

    @Override
    public @NonNull Sound getLavaFishingSwallowSound() {
        Sound s = parseSound(getConfig().getString("lava.swallow-sound", "BLOCK_LAVA_EXTINGUISH"),
            Sound.Source.BLOCK, 1.0f, 1.0f);
        return s != null ? s : Sound.sound(org.bukkit.Sound.BLOCK_LAVA_EXTINGUISH,
            Sound.Source.BLOCK, 1.0f, 1.0f);
    }

    @Override
    public @NonNull Sound getVoidFishingSwallowSound() {
        Sound s = parseSound(getConfig().getString("void.swallow-sound", "ENTITY_ENDERMAN_TELEPORT"),
            Sound.Source.AMBIENT, 0.25f, 0.1f);
        return s != null ? s : Sound.sound(org.bukkit.Sound.ENTITY_ENDERMAN_TELEPORT,
            Sound.Source.AMBIENT, 0.25f, 0.1f);
    }

    @Override
    public @NonNull Sound getLavaFishingBiteSound() {
        Sound s = parseSound(getConfig().getString("lava.bite-sound", "ENTITY_FISHING_BOBBER_SPLASH"),
            Sound.Source.BLOCK, 0.25f, 0.5f);
        return s != null ? s : Sound.sound(org.bukkit.Sound.ENTITY_FISHING_BOBBER_SPLASH,
            Sound.Source.BLOCK, 0.25f, 0.5f);
    }

    @Override
    public @NonNull Sound getVoidFishingBiteSound() {
        Sound s = parseSound(getConfig().getString("void.bite-sound", "ENTITY_FOX_BITE"),
            Sound.Source.AMBIENT, 0.25f, 0.1f);
        return s != null ? s : Sound.sound(org.bukkit.Sound.ENTITY_FOX_BITE,
            Sound.Source.AMBIENT, 0.25f, 0.1f);
    }

    @Override @Nullable public String getLavaFishingPermission() {
        String perm = getConfig().getString("lava.permission", "");
        return perm.isEmpty() ? null : perm;
    }

    @Override @Nullable public String getVoidFishingPermission() {
        String perm = getConfig().getString("void.permission", "");
        return perm.isEmpty() ? null : perm;
    }

    @Override
    public @NonNull ParticleFactory getLavaFishingLureParticles() {
        return lavaParticles != null ? lavaParticles : new ParticleFactory(List.of());
    }

    @Override
    public @NonNull ParticleFactory getVoidFishingLureParticles() {
        return voidParticles != null ? voidParticles : new ParticleFactory(List.of());
    }

    @Override
    public @NonNull Predicate<Player> getLavaPredicate() {
        return player -> {
            var item = player.getInventory().getItemInMainHand();
            if (item.getType() != org.bukkit.Material.FISHING_ROD) return false;
            var meta = item.getItemMeta();
            if (meta == null || !meta.hasCustomModelData()) return false;
            int cmd = meta.getCustomModelData();
            return lavaRodCmds.contains(cmd);
        };
    }

    @Override
    public @NonNull Predicate<Player> getVoidPredicate() {
        return player -> {
            var item = player.getInventory().getItemInMainHand();
            if (item.getType() != org.bukkit.Material.FISHING_ROD) return false;
            var meta = item.getItemMeta();
            if (meta == null || !meta.hasCustomModelData()) return false;
            int cmd = meta.getCustomModelData();
            return voidRodCmds.contains(cmd);
        };
    }
}
