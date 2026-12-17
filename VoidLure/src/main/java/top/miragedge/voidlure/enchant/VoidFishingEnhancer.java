package top.miragedge.voidlure.enchant;

import com.oheers.fish.api.events.EMFFishCaughtEvent;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import top.miragedge.voidlure.VoidLurePlugin;
import top.miragedge.voidlure.config.VoidLureConfig;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * VoidLure v2 核心增强器。
 * 监听 EMF 的 EMFFishCaughtEvent，在 EMF 发放鱼获后执行补充处理。
 * 职责：特殊掉落、群系特产、XP 球、成就触发。
 *
 * 通过 IFish.getName() 获取鱼名，与配置中的虚空鱼/岩浆鱼名列表
 * 进行大小写不敏感匹配，只有匹配的鱼才会触发增强效果。
 */
public class VoidFishingEnhancer implements Listener {

    private final VoidLureConfig config;
    private final SpecialDropManager specialDropManager;
    private final BiomeLootManager biomeLootManager;
    private final XpManager xpManager;
    private final AchievementManager achievementManager;

    public VoidFishingEnhancer(@NotNull VoidLureConfig config,
                                @NotNull SpecialDropManager specialDropManager,
                                @NotNull BiomeLootManager biomeLootManager,
                                @NotNull XpManager xpManager,
                                @NotNull AchievementManager achievementManager) {
        this.config = config;
        this.specialDropManager = specialDropManager;
        this.biomeLootManager = biomeLootManager;
        this.xpManager = xpManager;
        this.achievementManager = achievementManager;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onFishCaught(EMFFishCaughtEvent event) {
        if (event.isCancelled()) return;
        if (event.getFish() == null || event.getPlayer() == null) return;

        Player player = event.getPlayer();
        World world = player.getWorld();
        World.Environment env = world.getEnvironment();

        // 只在末地/下界处理
        boolean isVoid = (env == World.Environment.THE_END);
        boolean isLava = (env == World.Environment.NETHER);
        if (!isVoid && !isLava) return;

        // 通过鱼名判断是否为虚空鱼/岩浆鱼（大小写不敏感）
        String fishName = event.getFish().getName();
        if (fishName == null) return;
        String fishNameLower = fishName.toLowerCase(Locale.ROOT);

        // 获取小写的鱼名集合
        Set<String> voidFishNames = toLowerCaseSet(config.getVoidFishNames());
        Set<String> lavaFishNames = toLowerCaseSet(config.getLavaFishNames());

        boolean isVoidFish = isVoid && voidFishNames.contains(fishNameLower);
        boolean isLavaFish = isLava && lavaFishNames.contains(fishNameLower);

        // 非虚空/岩浆鱼 → 不处理（排除末地水塘中的普通鱼）
        if (!isVoidFish && !isLavaFish) return;

        Location hookLoc = player.getLocation();
        int luckLevel = getLuckOfTheSea(player);

        // 特殊掉落（仅虚空鱼）
        if (isVoidFish) {
            specialDropManager.handle(player, hookLoc, luckLevel);
        }

        // 群系特产（仅虚空鱼）
        if (isVoidFish) {
            biomeLootManager.handle(player, hookLoc);
        }

        // XP 球（所有虚空/岩浆钓鱼）
        xpManager.handle(hookLoc);

        // 成就（仅虚空鱼）
        if (isVoidFish) {
            achievementManager.checkVoidReels(player);
        }

        if (config.isDebug()) {
            VoidLurePlugin.getInstance().getLogger().info(
                "[VoidFishing] Processed " + fishName + " for " + player.getName()
                + " (void=" + isVoidFish + ", lava=" + isLavaFish + ")");
        }
    }

    /**
     * 将字符串集合转换为小写集合（大小写不敏感匹配用）。
     */
    private Set<String> toLowerCaseSet(Set<String> input) {
        Set<String> result = new HashSet<>();
        for (String s : input) {
            if (s != null) result.add(s.toLowerCase(Locale.ROOT));
        }
        return result;
    }

    /**
     * 读取玩家手中鱼竿的 luck_of_the_sea 附魔等级。
     */
    private int getLuckOfTheSea(@NotNull Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        if (mainHand.getType().name().endsWith("FISHING_ROD")) {
            return mainHand.getEnchantmentLevel(Enchantment.LUCK_OF_THE_SEA);
        }
        ItemStack offHand = player.getInventory().getItemInOffHand();
        if (offHand.getType().name().endsWith("FISHING_ROD")) {
            return offHand.getEnchantmentLevel(Enchantment.LUCK_OF_THE_SEA);
        }
        return 0;
    }
}