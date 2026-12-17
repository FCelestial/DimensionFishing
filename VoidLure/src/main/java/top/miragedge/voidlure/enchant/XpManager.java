package top.miragedge.voidlure.enchant;

import org.bukkit.Location;
import org.bukkit.entity.ExperienceOrb;
import org.jetbrains.annotations.NotNull;
import top.miragedge.voidlure.VoidLurePlugin;
import top.miragedge.voidlure.config.VoidLureConfig;

import java.util.Random;

/**
 * 经验球管理器。
 * 在钓鱼位置生成一个经验球（对应数据包中 as_player/xp.mcfunction 的逻辑）。
 */
public class XpManager {

    private final VoidLureConfig config;
    private final Random random = new Random();

    public XpManager(@NotNull VoidLureConfig config) {
        this.config = config;
    }

    /**
     * 在指定位置生成 XP 球。
     */
    public void handle(@NotNull Location location) {
        if (!config.isXpEnabled()) return;
        if (location.getWorld() == null) return;

        int min = config.getXpMinValue();
        int max = config.getXpMaxValue();
        int value = random.nextInt(min, max + 1);

        ExperienceOrb orb = location.getWorld().spawn(location, ExperienceOrb.class);
        orb.setExperience(value);
    }
}