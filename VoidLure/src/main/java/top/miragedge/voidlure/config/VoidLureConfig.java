package top.miragedge.voidlure.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import top.miragedge.voidlure.VoidLurePlugin;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;

/**
 * VoidLure v2 配置封装。
 * 从 config.yml 读取所有配置项。
 */
public class VoidLureConfig {

    private final VoidLurePlugin plugin;
    private final Logger logger;

    public VoidLureConfig(VoidLurePlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    public void reload() {
        plugin.reloadConfig();
        logger.info("VoidLure config reloaded.");
    }

    public boolean isDebug() {
        return plugin.getConfig().getBoolean("debug", false);
    }

    // ================================================================
    // Void Fish Names
    // ================================================================

    public Set<String> getVoidFishNames() {
        return new HashSet<>(plugin.getConfig().getStringList("void-fish-names"));
    }

    public Set<String> getLavaFishNames() {
        return new HashSet<>(plugin.getConfig().getStringList("lava-fish-names"));
    }

    // ================================================================
    // Special Drops
    // ================================================================

    public boolean isSpecialDropsEnabled() {
        return plugin.getConfig().getBoolean("special-drops.enabled", true);
    }

    public boolean isFisherOfVoidsEnabled() {
        return plugin.getConfig().getBoolean("special-drops.void.fisher-of-voids.enabled", true);
    }

    public double getFisherOfVoidsBaseChance() {
        return plugin.getConfig().getDouble("special-drops.void.fisher-of-voids.base-chance", 3.0);
    }

    public double getFisherOfVoidsLuckBonus() {
        return plugin.getConfig().getDouble("special-drops.void.fisher-of-voids.luck-bonus", 0.5);
    }

    public boolean isPufferfishEnabled() {
        return plugin.getConfig().getBoolean("special-drops.void.pufferfish.enabled", true);
    }

    public double getPufferfishBaseChance() {
        return plugin.getConfig().getDouble("special-drops.void.pufferfish.base-chance", 1.0);
    }

    public double getPufferfishLuckBonus() {
        return plugin.getConfig().getDouble("special-drops.void.pufferfish.luck-bonus", 0.2);
    }

    // ================================================================
    // Biome Loot
    // ================================================================

    public boolean isBiomeLootEnabled() {
        return plugin.getConfig().getBoolean("biome-loot.enabled", true);
    }

    /**
     * 获取指定群系的特产物品列表。
     * 返回列表：List of {material, min, max, weight}
     */
    @NotNull
    public List<BiomeLootEntry> getBiomeLoot(String biomeName) {
        List<BiomeLootEntry> entries = new ArrayList<>();
        ConfigurationSection biomeSection = plugin.getConfig()
                .getConfigurationSection("biome-loot.biomes." + biomeName);
        if (biomeSection == null) return entries;

        for (String key : biomeSection.getKeys(false)) {
            ConfigurationSection entry = biomeSection.getConfigurationSection(key);
            if (entry == null) continue;
            String material = entry.getString("item");
            int min = entry.getInt("min", 1);
            int max = entry.getInt("max", 1);
            int weight = entry.getInt("weight", 1);
            if (material != null) {
                entries.add(new BiomeLootEntry(material, min, max, weight));
            }
        }
        return entries;
    }

    // ================================================================
    // XP
    // ================================================================

    public boolean isXpEnabled() {
        return plugin.getConfig().getBoolean("xp.enabled", true);
    }

    public int getXpMinValue() {
        return plugin.getConfig().getInt("xp.min-value", 2);
    }

    public int getXpMaxValue() {
        return plugin.getConfig().getInt("xp.max-value", 9);
    }

    // ================================================================
    // Achievements
    // ================================================================

    public boolean isVoidReelsEnabled() {
        return plugin.getConfig().getBoolean("achievements.void-reels.enabled", true);
    }

    public String getVoidReelsAdvancement() {
        return plugin.getConfig().getString("achievements.void-reels.advancement",
                "stellarity:void_fishing/void_reels");
    }

    public String getVoidReelsCriteria() {
        return plugin.getConfig().getString("achievements.void-reels.criteria", "cast_fish");
    }

    // ================================================================
    // Crafting Whitelist（合成白名单）
    // 允许这些材质的 EMF 鱼参与合成，抵消 EMF prevent-crafting 的保护
    // ================================================================

    public boolean isCraftWhitelistEnabled() {
        return plugin.getConfig().getBoolean("craft-whitelist.enabled", true);
    }

    /**
     * 返回大写材质名集合（如 NAUTILUS_SHELL），用于与 ItemStack.getType().name() 比较。
     */
    public Set<String> getCraftWhitelistMaterials() {
        Set<String> materials = new HashSet<>();
        for (String material : plugin.getConfig().getStringList("craft-whitelist.materials")) {
            if (material != null && !material.isBlank()) {
                materials.add(material.trim().toUpperCase(Locale.ROOT));
            }
        }
        return materials;
    }

    /**
     * 内部数据类：群系特产条目
     */
    public static class BiomeLootEntry {
        private final String material;
        private final int minCount;
        private final int maxCount;
        private final int weight;

        public BiomeLootEntry(String material, int minCount, int maxCount, int weight) {
            this.material = material;
            this.minCount = minCount;
            this.maxCount = maxCount;
            this.weight = weight;
        }

        public String getMaterial() { return material; }
        public int getMinCount() { return minCount; }
        public int getMaxCount() { return maxCount; }
        public int getWeight() { return weight; }
    }
}