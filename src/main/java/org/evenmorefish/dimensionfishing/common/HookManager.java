package org.evenmorefish.dimensionfishing.common;

import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.scheduler.BukkitTask;
import org.evenmorefish.dimensionfishing.DimensionFishing;
import org.evenmorefish.dimensionfishing.util.Keys;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public class HookManager {

    private static final HookManager instance = new HookManager();
    private BukkitTask task;
    private final Map<UUID, TrackedHook> trackedHooks = new HashMap<>();

    private HookManager() {}

    public static @NonNull HookManager getInstance() {
        return instance;
    }

    /**
     * 获取所有正在被追踪的鱼钩（只读视图）。
     * <p>
     * 用于加载器在 Folia 兼容的调度循环中更新钩子位置缓存，
     * 以便在鱼钩销毁后（TrackedHook.reel() 调用 invalidate() 在 callEvent() 之前），
     * 桥接器仍能获取正确的钓鱼位置（修复 B1/B2）。
     * <p>
     * 返回不可修改视图，调用方不应尝试修改。
     *
     * @return 追踪钩子的不可修改视图
     */
    public Collection<TrackedHook> getActiveHooks() {
        return Collections.unmodifiableCollection(trackedHooks.values());
    }

    public void load() {
        this.task = Bukkit.getScheduler().runTaskTimer(
            DimensionFishing.getInstance().getPlugin(),
            () -> {
                Iterator<TrackedHook> iterator = trackedHooks.values().iterator();
                while (iterator.hasNext()) {
                    TrackedHook hook = iterator.next();
                    hook.tick();
                    if (!hook.isShouldCustomTick()) {
                        iterator.remove();
                    }
                }
            },
            1L,
            1L
        );
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public void trackHook(@NotNull TrackedHook hook) {
        this.trackedHooks.put(hook.getFishHook().getUniqueId(), hook);
    }

    public void checkCaughtEntity(@NonNull PlayerFishEvent event) {
        Entity entity = event.getCaught();
        if (entity == null) {
            return;
        }
        if (entity.getPersistentDataContainer().has(Keys.STAND_KEY)) {
            TrackedHook tracked = trackedHooks.remove(event.getHook().getUniqueId());
            if (tracked == null) {
                return;
            }
            tracked.reel();
            event.setCancelled(true);
        }
    }

}
