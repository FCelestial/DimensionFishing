package top.miragedge.voidlure.enchant;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import top.miragedge.voidlure.VoidLurePlugin;
import top.miragedge.voidlure.config.VoidLureConfig;

/**
 * 成就管理器。
 * 触发虚空钓鱼相关的数据包成就：
 * - void_reels（虚空钓鱼）：首次虚空钓鱼
 * - topped_off（圆满）：食用 10 条晶心鱼（由 FEC 触发）
 */
public class AchievementManager {

    private final VoidLureConfig config;

    public AchievementManager(@NotNull VoidLureConfig config) {
        this.config = config;
    }

    /**
     * 检查并触发「虚空钓鱼」成就。
     * 首次虚空钓鱼时触发，对应数据包中 stellarity:void_fishing/void_reels。
     */
    public void checkVoidReels(@NotNull Player player) {
        if (!config.isVoidReelsEnabled()) return;

        Advancement advancement = Bukkit.getAdvancement(
                NamespacedKey.fromString(config.getVoidReelsAdvancement()));
        if (advancement == null) {
            VoidLurePlugin.getInstance().getLogger().warning(
                    "Advancement not found: " + config.getVoidReelsAdvancement());
            return;
        }

        AdvancementProgress progress = player.getAdvancementProgress(advancement);
        if (!progress.isDone()) {
            progress.awardCriteria(config.getVoidReelsCriteria());
            if (config.isDebug()) {
                VoidLurePlugin.getInstance().getLogger().info(
                        "Granted void_reels achievement to " + player.getName());
            }
        }
    }
}