package net.starwhite.starrestart;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.UUID;

public final class AfkHook {

    private static Plugin essentialsPlugin;
    private static Method essGetUserMethod;
    private static Method essIsAfkMethod;

    private static Object cmiInstance;
    private static Method cmiGetPlayerManagerMethod;
    private static Method cmiGetUserMethod;
    private static Method cmiIsAfkMethod;

    static {
        try {
            Plugin ess = Bukkit.getPluginManager().getPlugin("Essentials");
            if (ess != null && ess.isEnabled()) {
                essentialsPlugin = ess;
                essGetUserMethod = ess.getClass().getMethod("getUser", Player.class);
                Class<?> userClass = Class.forName("com.earth2me.essentials.User");
                essIsAfkMethod = userClass.getMethod("isAfk");
            }
        } catch (Throwable ignored) {
        }

        try {
            Plugin cmi = Bukkit.getPluginManager().getPlugin("CMI");
            if (cmi != null && cmi.isEnabled()) {
                Class<?> cmiClass = Class.forName("com.Zrips.CMI.CMI");
                cmiInstance = cmiClass.getMethod("getInstance").invoke(null);
                cmiGetPlayerManagerMethod = cmiClass.getMethod("getPlayerManager");
                Object pm = cmiGetPlayerManagerMethod.invoke(cmiInstance);
                cmiGetUserMethod = pm.getClass().getMethod("getUser", UUID.class);
                Class<?> cmiUserClass = Class.forName("com.Zrips.CMI.Containers.CMIUser");
                cmiIsAfkMethod = cmiUserClass.getMethod("isAfk");
            }
        } catch (Throwable ignored) {
        }
    }

    private AfkHook() {
    }

    public static int getActiveOnlineCount(boolean ignoreAfk) {
        if (!ignoreAfk || (essentialsPlugin == null && cmiInstance == null)) {
            return Bukkit.getOnlinePlayers().size();
        }

        int active = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!isPlayerAfk(player)) {
                active++;
            }
        }
        return active;
    }

    public static boolean isPlayerAfk(Player player) {
        if (essentialsPlugin != null && essGetUserMethod != null && essIsAfkMethod != null) {
            try {
                Object user = essGetUserMethod.invoke(essentialsPlugin, player);
                if (user != null && (boolean) essIsAfkMethod.invoke(user)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }

        if (cmiInstance != null && cmiGetPlayerManagerMethod != null && cmiGetUserMethod != null && cmiIsAfkMethod != null) {
            try {
                Object pm = cmiGetPlayerManagerMethod.invoke(cmiInstance);
                Object user = cmiGetUserMethod.invoke(pm, player.getUniqueId());
                if (user != null && (boolean) cmiIsAfkMethod.invoke(user)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }

        return false;
    }
}
