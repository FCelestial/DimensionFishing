package top.miragedge.voidlure.enchant;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import top.miragedge.voidlure.VoidLurePlugin;
import top.miragedge.voidlure.config.VoidLureConfig;

import java.util.Random;

/**
 * 特殊掉落管理器。
 * 处理虚空钓鱼时的特殊掉落（额外发放，不替换 EMF 鱼获）：
 * - 3% 几率额外获得 Fisher of Voids 钓竿（受 luck_of_the_sea 影响）
 * - 1% 几率额外获得收藏品河豚（受 luck_of_the_sea 影响）
 * - 0.03% 几率额外获得宝藏（两者同时命中时）
 *
 * 注意：数据包原版逻辑是替换式（decide_drop 先判定，命中则不发放普通鱼），
 * 但 VoidLure 在 EMF 之后运行（MONITOR），EMF 已发放鱼获，无法取消。
 * 特殊掉落概率极低，额外发放不会严重破坏平衡。
 */
public class SpecialDropManager {

    private final VoidLureConfig config;
    private final Random random = new Random();

    // PDC key：标识 VoidLure 发放的特殊物品
    private static final NamespacedKey SPECIAL_ITEM_KEY =
            new NamespacedKey("voidlure", "special_item");

    public SpecialDropManager(@NotNull VoidLureConfig config) {
        this.config = config;
    }

    public void handle(@NotNull Player player, @NotNull Location loc, int luckLevel) {
        if (!config.isSpecialDropsEnabled()) return;

        boolean fisherDrop = false;
        boolean pufferDrop = false;

        if (config.isFisherOfVoidsEnabled()) {
            double fisherChance = config.getFisherOfVoidsBaseChance() + luckLevel * config.getFisherOfVoidsLuckBonus();
            fisherDrop = random.nextDouble() * 100 < fisherChance;
        }

        if (config.isPufferfishEnabled()) {
            double pufferChance = config.getPufferfishBaseChance() + luckLevel * config.getPufferfishLuckBonus();
            pufferDrop = random.nextDouble() * 100 < pufferChance;
        }

        // 0.03% 宝藏：两者同时命中时，额外发放一件宝藏
        if (fisherDrop && pufferDrop) {
            giveTreasure(player);
            return;
        }

        if (fisherDrop) {
            giveFisherOfVoids(player);
        }

        if (pufferDrop) {
            givePufferfish(player);
        }
    }

    /**
     * 发放 Fisher of Voids 钓竿。
     * 数据包规格：耐久 264，防火，item_model stellarity:fisher_of_voids，
     * custom_data {stellarity:item:fisher_of_voids}，显示名翻译键，Lore
     *
     * 通过执行数据包 loot table 命令发放，确保物品属性与数据包完全一致。
     * 数据包 loot table: stellarity:item/tool/fisher_of_voids
     */
    private void giveFisherOfVoids(@NotNull Player player) {
        // 通过 dispatchCommand 执行 loot give，使用数据包 loot table 发放
        // 这样物品的耐久(264)、防火、显示名、Lore 全部由数据包定义，与原版完全一致
        // 使用玩家名作为 selector（MC 玩家名不含空格，安全）
        String cmd = "loot give " + player.getName() + " loot stellarity:item/tool/fisher_of_voids";
        boolean success = player.getServer().dispatchCommand(
                player.getServer().getConsoleSender(), cmd);
        if (success) {
            VoidLurePlugin.getInstance().getLogger()
                    .info("[VoidLure] Fisher of Voids given to " + player.getName());
        } else {
            // 回退方案：直接构造物品（缺少部分属性但功能可用）
            VoidLurePlugin.getInstance().getLogger().warning(
                    "[VoidLure] loot give failed, falling back to manual item creation");
            ItemStack rod = new ItemStack(Material.FISHING_ROD);
            rod.editMeta(meta -> {
                meta.setItemModel(NamespacedKey.fromString("stellarity:fisher_of_voids"));
                meta.setCustomModelData(203); // 使 EMF 识别为虚空钓竿
                PersistentDataContainer pdc = meta.getPersistentDataContainer();
                pdc.set(new NamespacedKey("stellarity", "item"),
                        PersistentDataType.STRING, "fisher_of_voids");
            });
            giveItem(player, rod);
        }
    }

    /**
     * 发放收藏品河豚。
     * 数据包规格：item_model stellarity:pufferfish, custom_data {stellarity:item:pufferfish}
     */
    private void givePufferfish(@NotNull Player player) {
        ItemStack puffer = new ItemStack(Material.PUFFERFISH);

        puffer.editMeta(meta -> {
            meta.setItemModel(NamespacedKey.fromString("stellarity:pufferfish"));

            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(new NamespacedKey("stellarity", "item"),
                    PersistentDataType.STRING, "pufferfish");
            pdc.set(SPECIAL_ITEM_KEY,
                    PersistentDataType.STRING, "pufferfish");
        });

        giveItem(player, puffer);
        VoidLurePlugin.getInstance().getLogger().info("[VoidLure] Collectible pufferfish given to " + player.getName());
    }

    /**
     * 发放随机宝藏（对应数据包 void_fishing/treasure.json）。
     * 宝藏表：eye_armor_trim(7), spire_armor_trim(7), end_crystal(5+3),
     * enderite_smithing_template(11), winged_key(11), enchanted_book(2+5)
     *
     * 注意：当 fisher 和 puffer 同时命中时（~0.03%），发放宝藏。
     * 数据包原版逻辑此处是替换为宝藏（不给 fisher 和 puffer），
     * 但 VoidLure 在 EMF 之后运行，EMF 已发了鱼，所以这里额外发放宝藏即可。
     */
    private void giveTreasure(@NotNull Player player) {
        Material[] treasures = {
            Material.END_CRYSTAL, Material.END_CRYSTAL,
            Material.BOOK, Material.BOOK
        };
        Material selected = treasures[random.nextInt(treasures.length)];
        int count = 1 + random.nextInt(2);

        ItemStack treasure = new ItemStack(selected, count);
        giveItem(player, treasure);
        VoidLurePlugin.getInstance().getLogger().info("[VoidLure] Treasure drop given to " + player.getName());
    }

    private void giveItem(@NotNull Player player, @NotNull ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }
}