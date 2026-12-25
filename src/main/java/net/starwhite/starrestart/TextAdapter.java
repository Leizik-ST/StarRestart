package net.starwhite.starrestart;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextAdapter {

    private static final boolean HAS_ADVENTURE;
    private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static Object miniMessageInstance;

    static {
        boolean supported = false;
        try {
            Class.forName("net.kyori.adventure.text.minimessage.MiniMessage");
            Player.class.getMethod("sendActionBar", Component.class);
            Player.class.getMethod("showBossBar", BossBar.class);
            miniMessageInstance = MiniMessage.miniMessage();
            supported = true;
        } catch (Throwable ignored) {
        }
        HAS_ADVENTURE = supported;
    }

    private TextAdapter() {
    }

    public static boolean supportsAdventure() {
        return HAS_ADVENTURE;
    }

    public static void sendMessage(CommandSender sender, String raw) {
        if (raw == null || raw.isEmpty()) return;
        if (HAS_ADVENTURE) {
            sender.sendMessage(parseAdventure(raw));
        } else {
            sender.sendMessage(parseLegacy(raw));
        }
    }

    public static void broadcast(String raw) {
        if (raw == null || raw.isEmpty()) return;
        if (HAS_ADVENTURE) {
            Bukkit.broadcast(parseAdventure(raw));
        } else {
            Bukkit.broadcastMessage(parseLegacy(raw));
        }
    }

    public static void sendActionBarToAll(String raw) {
        if (raw == null || raw.isEmpty()) return;
        if (HAS_ADVENTURE) {
            Component component = parseAdventure(raw);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendActionBar(component);
            }
        } else {
            TextComponent component = new TextComponent(parseLegacy(raw));
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.spigot().sendMessage(ChatMessageType.ACTION_BAR, component);
            }
        }
    }

    public static void sendTitleToAll(String titleRaw, String subRaw) {
        if (HAS_ADVENTURE) {
            Component titleComponent = parseAdventure(titleRaw);
            Component subComponent = parseAdventure(subRaw);
            Title.Times times = Title.Times.times(
                    Duration.ZERO,
                    Duration.ofMillis(1100),
                    Duration.ofMillis(200)
            );
            Title title = Title.title(titleComponent, subComponent, times);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.showTitle(title);
            }
        } else {
            String title = parseLegacy(titleRaw);
            String sub = parseLegacy(subRaw);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.sendTitle(title, sub, 0, 22, 4);
            }
        }
    }

    public static void kickAll(String raw) {
        if (HAS_ADVENTURE) {
            Component component = parseAdventure(raw);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.kick(component);
            }
        } else {
            String message = parseLegacy(raw);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.kickPlayer(message);
            }
        }
    }

    public static Component parseAdventure(String text) {
        MiniMessage mm = (MiniMessage) miniMessageInstance;
        if (text.contains("&") || text.contains("§")) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize(text);
        }
        return mm.deserialize(text);
    }

    public static String parseLegacy(String text) {
        if (text == null) return "";
        String cleaned = text.replaceAll("<gradient:[^>]+>", "&6")
                .replace("</gradient>", "")
                .replace("<bold>", "&l").replace("</bold>", "&r")
                .replace("<red>", "&c").replace("</red>", "")
                .replace("<yellow>", "&e").replace("</yellow>", "")
                .replace("<green>", "&a").replace("</green>", "")
                .replace("<gold>", "&6").replace("</gold>", "")
                .replace("<gray>", "&7").replace("</gray>", "")
                .replace("<white>", "&f").replace("</white>", "")
                .replace("<dark_gray>", "&8").replace("</dark_gray>", "");

        Matcher matcher = HEX_PATTERN.matcher(cleaned);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(buffer, ChatColor.of("#" + matcher.group(1)).toString());
        }
        matcher.appendTail(buffer);
        return ChatColor.translateAlternateColorCodes('&', buffer.toString());
    }

    public static BarColor parseBukkitBarColor(String name) {
        try {
            return BarColor.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return BarColor.RED;
        }
    }

    public static BarStyle parseBukkitBarStyle(String name) {
        String normalized = name.toUpperCase(Locale.ROOT).replace("NOTCHED_", "SEGMENTED_").replace("PROGRESS", "SOLID");
        try {
            return BarStyle.valueOf(normalized);
        } catch (Exception e) {
            return BarStyle.SEGMENTED_10;
        }
    }

    public static BossBar.Color parseAdventureBarColor(String name) {
        try {
            return BossBar.Color.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            return BossBar.Color.RED;
        }
    }

    public static BossBar.Overlay parseAdventureBarOverlay(String name) {
        String normalized = name.toUpperCase(Locale.ROOT).replace("SEGMENTED_", "NOTCHED_").replace("SOLID", "PROGRESS");
        try {
            return BossBar.Overlay.valueOf(normalized);
        } catch (Exception e) {
            return BossBar.Overlay.NOTCHED_10;
        }
    }
}
