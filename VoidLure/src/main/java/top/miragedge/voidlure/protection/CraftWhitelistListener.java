package top.miragedge.voidlure.protection;

import com.oheers.fish.baits.manager.BaitManager;
import com.oheers.fish.config.MainConfig;
import com.oheers.fish.fishing.items.FishManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.inventory.ItemStack;
import top.miragedge.voidlure.config.VoidLureConfig;

import java.util.Set;

/**
 * 合成白名单监听器：让白名单材质的 EMF 鱼重新参与合成。
 *
 * <p>背景：EMF 的 {@code item-protection.prevent-crafting: true} 会在
 * {@link CraftItemEvent}（NORMAL 优先级）中取消「合成矩阵里存在 EMF 鱼/鱼饵」
 * 的合成 —— 任何被 EMF 发放的鱼都带有 EMF_FISH_NAME NBT，因此钓上来的
 * 鹦鹉螺壳（海螺）无法合成潮涌核心。</p>
 *
 * <p>本监听器以 {@code HIGHEST + ignoreCancelled=false} 注册，在 EMF 之后运行：
 * 仅当矩阵里的 EMF 鱼全部属于白名单材质、且不存在鱼饵/非白名单 EMF 鱼时，
 * 把取消状态改回 false。非白名单材质（如 NETHER_STAR 海星、SHULKER_SHELL
 * 黑洞鱼）仍保持 EMF 的保护。</p>
 */
public class CraftWhitelistListener implements Listener {

    private final VoidLureConfig config;

    public CraftWhitelistListener(VoidLureConfig config) {
        this.config = config;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onCraft(CraftItemEvent event) {
        // 1. 功能开关
        if (!config.isCraftWhitelistEnabled()) return;

        // 2. 只有 EMF 的 item-protection.prevent-crafting 开启时才介入；
        //    关闭时 EMF 不会取消事件，其它插件的取消原因与我们无关，一律不动
        if (!MainConfig.getInstance().preventCrafting()) return;

        // 3. EMF 监听器（NORMAL 优先级）已取消事件时才需要放行
        if (!event.isCancelled()) return;

        Set<String> whitelist = config.getCraftWhitelistMaterials();
        if (whitelist.isEmpty()) return;

        boolean sawWhitelistedFish = false;

        for (ItemStack item : event.getInventory().getMatrix()) {
            if (item == null || item.getType().isAir()) continue;

            // EMF 鱼：必须是白名单材质，否则保留 EMF 的取消（防海星→信标等）
            if (FishManager.getInstance().isFish(item)) {
                if (!whitelist.contains(item.getType().name())) {
                    return;
                }
                sawWhitelistedFish = true;
                continue;
            }

            // 鱼饵：保留 EMF 的保护
            if (BaitManager.getInstance().isBait(item)) {
                return;
            }
        }

        // 矩阵中至少有一条白名单 EMF 鱼，且没有其他被保护物品 → 放行合成
        if (sawWhitelistedFish) {
            event.setCancelled(false);
        }
    }
}
