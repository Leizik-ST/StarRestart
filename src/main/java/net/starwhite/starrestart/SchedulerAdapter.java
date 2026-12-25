package net.starwhite.starrestart;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;
import java.util.function.Consumer;

public final class SchedulerAdapter {

    private static final boolean IS_FOLIA;

    static {
        boolean folia = false;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            folia = true;
        } catch (ClassNotFoundException ignored) {
        }
        IS_FOLIA = folia;
    }

    private SchedulerAdapter() {
    }

    public static TaskHandle runTimer(Plugin plugin, Runnable action, long delayTicks, long periodTicks) {
        if (IS_FOLIA) {
            try {
                Method getGlobalScheduler = Bukkit.class.getMethod("getGlobalRegionScheduler");
                Object scheduler = getGlobalScheduler.invoke(null);
                Method runAtFixedRate = scheduler.getClass().getMethod(
                        "runAtFixedRate", Plugin.class, Consumer.class, long.class, long.class
                );
                Consumer<Object> consumer = task -> action.run();
                Object scheduledTask = runAtFixedRate.invoke(scheduler, plugin, consumer, Math.max(1L, delayTicks), periodTicks);
                return () -> {
                    try {
                        scheduledTask.getClass().getMethod("cancel").invoke(scheduledTask);
                    } catch (Throwable ignored) {
                    }
                };
            } catch (Throwable e) {
                plugin.getLogger().warning("Failed to schedule Folia task, falling back to Bukkit scheduler: " + e.getMessage());
            }
        }
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, action, delayTicks, periodTicks);
        return task::cancel;
    }

    public static void runLater(Plugin plugin, Runnable action, long delayTicks) {
        if (IS_FOLIA) {
            try {
                Method getGlobalScheduler = Bukkit.class.getMethod("getGlobalRegionScheduler");
                Object scheduler = getGlobalScheduler.invoke(null);
                Method runDelayed = scheduler.getClass().getMethod(
                        "runDelayed", Plugin.class, Consumer.class, long.class
                );
                Consumer<Object> consumer = task -> action.run();
                runDelayed.invoke(scheduler, plugin, consumer, Math.max(1L, delayTicks));
                return;
            } catch (Throwable ignored) {
            }
        }
        Bukkit.getScheduler().runTaskLater(plugin, action, delayTicks);
    }

    public interface TaskHandle {
        void cancel();
    }
}
