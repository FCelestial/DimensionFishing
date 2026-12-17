package top.miragedge.voidlure.enchant;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import top.miragedge.voidlure.VoidLurePlugin;
import top.miragedge.voidlure.config.VoidLureConfig;
import top.miragedge.voidlure.config.VoidLureConfig.BiomeLootEntry;

import java.util.List;
import java.util.Random;

/**
 * 群系特产管理器。
 * 根据玩家钓鱼所处的生物群系，随机发放一件特产物品。
 * 对应数据包中 void_fishing/drops/ 下各群系的特产掉落。
 */
public class BiomeLootManager {

    private final VoidLureConfig config;
    private final Random random = new Random();

    public BiomeLootManager(@NotNull VoidLureConfig config) {
        this.config = config;
    }

    /**
     * 根据钩子所在群系发放特产物品。
     */
    public void handle(@NotNull Player player, @NotNull Location hookLoc) {
        if (!config.isBiomeLootEnabled()) return;

        Biome biome = hookLoc.getBlock().getBiome();
        String biomeName = biome.getKey().toString();
        // 兼容 stellarity 命名空间群系
        if (!biomeName.contains(":")) {
            biomeName = "minecraft:" + biomeName;
        }

        List<BiomeLootEntry> entries = config.getBiomeLoot(biomeName);
        if (entries.isEmpty()) {
            // 尝试无命名空间版本
            String shortName = biomeName.substring(biomeName.indexOf(':') + 1);
            entries = config.getBiomeLoot(shortName);
        }
        if (entries.isEmpty()) return;

        // 加权随机选择一件
        BiomeLootEntry selected = weightedRandom(entries);
        if (selected == null) return;

        Material material = Material.matchMaterial(selected.getMaterial());
        if (material == null) {
            VoidLurePlugin.getInstance().getLogger().warning("Invalid biome loot material: " + selected.getMaterial());
            return;
        }

        int count = random.nextInt(selected.getMinCount(), selected.getMaxCount() + 1);
        ItemStack item = new ItemStack(material, count);
        player.getInventory().addItem(item).values()
                .forEach(leftover -> player.getWorld().dropItemNaturally(hookLoc, leftover));
    }

    private BiomeLootEntry weightedRandom(@NotNull List<BiomeLootEntry> entries) {
        int totalWeight = entries.stream().mapToInt(BiomeLootEntry::getWeight).sum();
        if (totalWeight <= 0) return null;
        int roll = random.nextInt(totalWeight);
        for (BiomeLootEntry entry : entries) {
            roll -= entry.getWeight();
            if (roll < 0) return entry;
        }
        return entries.get(entries.size() - 1);
    }
}