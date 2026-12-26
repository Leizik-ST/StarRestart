package net.leizik.starrestart;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class StarRestart extends JavaPlugin implements TabCompleter {

    private RestartManager manager;
    private FileConfiguration messagesConfig;
    private FileConfiguration soundsConfig;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadCustomConfigs();

        getServer().getMessenger().registerOutgoingPluginChannel(this, "BungeeCord");

        this.manager = new RestartManager(this);
        getServer().getPluginManager().registerEvents(manager, this);
        this.manager.start();

        var cmd = getCommand("starrestart");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new PapiHook().register();
        }

        printStartupBanner();
    }

    private void printStartupBanner() {
        String version = getDescription().getVersion();
        boolean isFolia = false;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            isFolia = true;
        } catch (ClassNotFoundException ignored) {}

        String coreMode = isFolia ? "§dFolia (Multi-Threaded)" : "§bPaper / Spigot";
        String lang = getConfig().getString("language", "en").toUpperCase(Locale.ROOT);

        var c = Bukkit.getConsoleSender();
        c.sendMessage("§8§m=======================================================");
        c.sendMessage("   §b§l____  _             §3§l____           _             _   ");
        c.sendMessage("  §b§l/ ___|| |_ __ _ _ __§3§l|  _ \\ ___  ___| |_ __ _ _ __| |_ ");
        c.sendMessage("  §b§l\\___ \\| __/ _` | '__§3§l| |_) / _ \\/ __| __/ _` | '__| __|");
        c.sendMessage("   §b§l___) | || (_| | |  §3§l|  _ <  __/\\__ \\ || (_| | |  | |_ ");
        c.sendMessage("  §b§l|____/ \\__\\__,_|_|  §3§l|_| \\_\\___||___/\\__\\__,_|_|   \\__|");
        c.sendMessage("");
        c.sendMessage("  §7Version: §f" + version + "   §8|   §7Developer: §e§l_Leizik_");
        c.sendMessage("  §7Platform: " + coreMode + "   §8|   §7Language: §f" + lang);
        c.sendMessage("  §7Status: §a§lEnabled and ready!");
        c.sendMessage("§8§m=======================================================");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.stop();
        }
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, "BungeeCord");
    }

    public void loadCustomConfigs() {
        saveIfNotExists("messages_en.yml");
        saveIfNotExists("messages_ru.yml");

        String lang = getConfig().getString("language", "en").toLowerCase(Locale.ROOT);
        String fileName = lang.equals("ru") ? "messages_ru.yml" : "messages_en.yml";

        messagesConfig = loadFile(fileName);
        soundsConfig = loadFile("sounds.yml");
    }

    private void saveIfNotExists(String name) {
        File file = new File(getDataFolder(), name);
        if (!file.exists()) {
            saveResource(name, false);
        }
    }

    private FileConfiguration loadFile(String name) {
        File file = new File(getDataFolder(), name);
        if (!file.exists()) {
            saveResource(name, false);
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    public FileConfiguration getMessagesConfig() {
        return messagesConfig;
    }

    public FileConfiguration getSoundsConfig() {
        return soundsConfig;
    }

    public String msg(String path, String time) {
        String prefix = messagesConfig.getString("prefix", "");
        return messagesConfig.getString(path, "")
                .replace("{prefix}", prefix)
                .replace("{time}", time);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!sender.hasPermission("starrestart.admin")) {
            TextAdapter.sendMessage(sender, msg("commands.no-permission", ""));
            return true;
        }
        if (args.length == 0) {
            TextAdapter.sendMessage(sender, msg("commands.usage", ""));
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "now":
                manager.setCountdown(5);
                TextAdapter.sendMessage(sender, msg("commands.started", manager.formatTime(5)));
                break;
            case "start": {
                Integer sec = parsePositiveInt(args);
                if (sec == null) {
                    TextAdapter.sendMessage(sender, msg("commands.usage", ""));
                    return true;
                }
                manager.setCountdown(sec);
                TextAdapter.sendMessage(sender, msg("commands.started", manager.formatTime(sec)));
                break;
            }
            case "delay": {
                Integer sec = parsePositiveInt(args);
                if (sec == null) {
                    TextAdapter.sendMessage(sender, msg("commands.usage", ""));
                    return true;
                }
                manager.addDelay(sec);
                TextAdapter.sendMessage(sender, msg("commands.added-time", manager.formatTime(sec)));
                break;
            }
            case "stop":
            case "cancel":
                manager.cancelCountdown();
                TextAdapter.sendMessage(sender, msg("commands.cancelled", ""));
                break;
            case "time":
            case "status": {
                int left = manager.getSecondsLeft();
                String text = left >= 0 ? manager.formatTime(left) : messagesConfig.getString("time-format.not-scheduled", "not scheduled");
                TextAdapter.sendMessage(sender, msg("commands.status", text));
                break;
            }
            case "reload":
                reloadConfig();
                loadCustomConfigs();
                manager.reload();
                TextAdapter.sendMessage(sender, msg("commands.reloaded", ""));
                break;
            default:
                TextAdapter.sendMessage(sender, msg("commands.usage", ""));
                break;
        }
        return true;
    }

    private Integer parsePositiveInt(String[] args) {
        if (args.length < 2) return null;
        try {
            int val = Integer.parseInt(args[1]);
            return val > 0 ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!sender.hasPermission("starrestart.admin")) return List.of();
        if (args.length == 1) {
            return Stream.of("now", "start", "delay", "stop", "time", "reload")
                    .filter(s -> s.startsWith(args[0].toLowerCase(Locale.ROOT)))
                    .collect(Collectors.toList());
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("start") || args[0].equalsIgnoreCase("delay"))) {
            return List.of("30", "60", "300", "600");
        }
        return List.of();
    }

    private class PapiHook extends PlaceholderExpansion {
        @Override
        public @NotNull String getIdentifier() {
            return "starrestart";
        }

        @Override
        public @NotNull String getAuthor() {
            return "_Leizik_";
        }

        @Override
        public @NotNull String getVersion() {
            return StarRestart.this.getDescription().getVersion();
        }

        @Override
        public boolean persist() {
            return true;
        }

        @Override
        public String onRequest(OfflinePlayer player, @NotNull String params) {
            int left = manager.getSecondsLeft();
            if (params.equalsIgnoreCase("time")) {
                return left >= 0 ? manager.formatTime(left) : messagesConfig.getString("time-format.none", "None");
            }
            if (params.equalsIgnoreCase("seconds")) {
                return String.valueOf(Math.max(0, left));
            }
            return null;
        }
    }
}
