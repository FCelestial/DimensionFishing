package top.miragedge.voidlure.enchant;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import top.miragedge.voidlure.VoidLurePlugin;
import top.miragedge.voidlure.config.VoidLureConfig;

/**
 * 晶心鱼成就监听器。
 * 监听玩家食用晶心鱼事件，在 FEC 处理完成后触发成就。
 * 数据包成就 "stellarity:void_fishing/topped_off" 需要玩家食用 10 条晶心鱼。
 *
 * 注意：FEC 的 CrystalHeartfishListener 在 NORMAL 优先级处理消费和 PDC 更新，
 * 本监听器在 MONITOR 优先级（FEC 之后），延迟 1 tick 检查 PDC 中的 heartfish_consumed 值。
 */
public class HeartfishAchievementListener implements Listener {

    private final VoidLureConfig config;

    // 与 FEC 保持一致的 PDC key
    // FEC 使用: new NamespacedKey(plugin, "heartfish_consumed") → fwindemikocore:heartfish_consumed
    private static final NamespacedKey HEARTFISH_KEY = new NamespacedKey("fwindemikocore", "heartfish_consumed");

    public HeartfishAchievementListener(@NotNull VoidLureConfig config) {
        this.config = config;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onHeartfishEat(PlayerItemConsumeEvent event) {
        if (event.isCancelled()) return;

        // 检测是否为晶心鱼（CMD 206）
        ItemStack item = event.getItem();
        if (item.getType() != Material.COOKED_COD && item.getType() != Material.TROPICAL_FISH) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null || !meta.hasCustomModelData()) return;
        if (meta.getCustomModelData() != 206) return;

        Player player = event.getPlayer();

        // 延迟 1 tick 确保 FEC 已更新 PDC
        // 使用 JavaPlugin 的 runTask（Paper 非 Folia 环境）
        VoidLurePlugin plugin = VoidLurePlugin.getInstance();
        if (plugin != null) {
            plugin.getServer().getScheduler().runTask(plugin, () -> {
            int consumed = player.getPersistentDataContainer()
                    .getOrDefault(HEARTFISH_KEY, PersistentDataType.INTEGER, 0);
            if (consumed >= 10) {
                grantToppedOffAchievement(player);
            }
        });
        }
    }

    private void grantToppedOffAchievement(@NotNull Player player) {
        Advancement advancement = Bukkit.getAdvancement(
                NamespacedKey.fromString("stellarity:void_fishing/topped_off"));
        if (advancement == null) {
            VoidLurePlugin.getInstance().getLogger().warning(
                    "Advancement not found: stellarity:void_fishing/topped_off");
            return;
        }
        AdvancementProgress progress = player.getAdvancementProgress(advancement);
        if (!progress.isDone()) {
            progress.awardCriteria("cardio");
            if (config.isDebug()) {
                VoidLurePlugin.getInstance().getLogger().info(
                        "Granted topped_off achievement to " + player.getName());
            }
        }
    }
}