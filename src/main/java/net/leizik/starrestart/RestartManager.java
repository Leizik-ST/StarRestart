package net.leizik.starrestart;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class RestartManager implements Listener {

    private final StarRestart plugin;
    private SchedulerAdapter.TaskHandle mainTask;
    private SchedulerAdapter.TaskHandle tpsTask;

    private BossBar adventureBar;
    private org.bukkit.boss.BossBar bukkitBar;
    private boolean barVisible = false;

    private int manualCountdown = -1;
    private int maxBarSeconds = 300;
    private int lowTpsDrops = 0;
    private int delaysPerformed = 0;
    private long enableTimestampMs = 0L;

    private final List<LocalTime> schedule = new ArrayList<>();
    private final Set<Integer> intervals = new HashSet<>();

    private boolean barEnabled;
    private boolean titleEnabled;
    private boolean soundsEnabled;
    private boolean fallbackEnabled;
    private boolean smartDelayEnabled;
    private boolean ignoreAfkPlayers;

    private int barFrom;
    private int titleFrom;
    private int fallbackSec;
    private int minPlayersDelay;
    private int delaySec;
    private int maxDelays;

    private String fallbackServer;
    private Sound tickSound;
    private Sound finalSound;
    private float tickVol;
    private float tickPitch;
    private float finalVol;
    private float finalPitch;
    private List<String> preCommands;

    public RestartManager(StarRestart plugin) {
        this.plugin = plugin;
        loadAll();
    }

    public void reload() {
        stop();
        loadAll();
        start();
    }

    public void loadAll() {
        var cfg = plugin.getConfig();
        var snd = plugin.getSoundsConfig();

        schedule.clear();
        var formatter = DateTimeFormatter.ofPattern("HH:mm:ss");
        for (String entry : cfg.getStringList("schedule")) {
            try {
                schedule.add(LocalTime.parse(entry, formatter));
            } catch (Exception e) {
                plugin.getLogger().warning("Invalid time format in schedule: " + entry);
            }
        }

        intervals.clear();
        intervals.addAll(cfg.getIntegerList("notify-intervals"));

        smartDelayEnabled = cfg.getBoolean("smart-delay.enabled", false);
        minPlayersDelay = cfg.getInt("smart-delay.min-players-to-delay", 250);
        ignoreAfkPlayers = cfg.getBoolean("smart-delay.ignore-afk-players", true);
        delaySec = cfg.getInt("smart-delay.delay-seconds", 900);
        maxDelays = cfg.getInt("smart-delay.max-delays", 2);

        barEnabled = cfg.getBoolean("bossbar.enabled", true);
        barFrom = cfg.getInt("bossbar.show-from-seconds", 300);
        String colorStr = cfg.getString("bossbar.color", "RED");
        String styleStr = cfg.getString("bossbar.style", "NOTCHED_10");

        if (TextAdapter.supportsAdventure()) {
            BossBar.Color color = TextAdapter.parseAdventureBarColor(colorStr);
            BossBar.Overlay overlay = TextAdapter.parseAdventureBarOverlay(styleStr);
            if (adventureBar == null) {
                adventureBar = BossBar.bossBar(Component.empty(), 1.0f, color, overlay);
            } else {
                adventureBar.color(color);
                adventureBar.overlay(overlay);
            }
        } else {
            org.bukkit.boss.BarColor color = TextAdapter.parseBukkitBarColor(colorStr);
            org.bukkit.boss.BarStyle style = TextAdapter.parseBukkitBarStyle(styleStr);
            if (bukkitBar == null) {
                bukkitBar = Bukkit.createBossBar("", color, style);
                bukkitBar.setVisible(false);
            } else {
                bukkitBar.setColor(color);
                bukkitBar.setStyle(style);
            }
        }

        titleEnabled = cfg.getBoolean("titles.enabled", true);
        titleFrom = cfg.getInt("titles.show-from-seconds", 5);

        soundsEnabled = snd.getBoolean("enabled", true);
        tickSound = parseSound(snd.getString("tick.sound", "BLOCK_NOTE_BLOCK_PLING"));
        tickVol = (float) snd.getDouble("tick.volume", 1.0);
        tickPitch = (float) snd.getDouble("tick.pitch", 1.5);
        finalSound = parseSound(snd.getString("final.sound", "ENTITY_ENDER_DRAGON_GROWL"));
        finalVol = (float) snd.getDouble("final.volume", 1.0);
        finalPitch = (float) snd.getDouble("final.pitch", 1.0);

        fallbackEnabled = cfg.getBoolean("fallback.enabled", false);
        fallbackServer = cfg.getString("fallback.server-name", "lobby");
        fallbackSec = cfg.getInt("fallback.seconds-before", 3);

        preCommands = cfg.getStringList("pre-restart-commands");
    }

    public void start() {
        this.enableTimestampMs = System.currentTimeMillis();
        mainTask = SchedulerAdapter.runTimer(plugin, this::tick, 20L, 20L);

        var cfg = plugin.getConfig();
        if (cfg.getBoolean("post-restart-commands.enabled", false)) {
            long delay = cfg.getInt("post-restart-commands.delay-seconds", 5) * 20L;
            List<String> postCmds = cfg.getStringList("post-restart-commands.commands");
            SchedulerAdapter.runLater(plugin, () ->
                    postCmds.forEach(cmd -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd)), delay);
        }

        if (cfg.getBoolean("tps-monitor.enabled", true)) {
            Method getTpsMethod = findTpsMethod();
            if (getTpsMethod != null) {
                long period = cfg.getInt("tps-monitor.check-interval-seconds", 30) * 20L;
                long graceMs = cfg.getInt("tps-monitor.startup-grace-seconds", 180) * 1000L;
                double minTps = cfg.getDouble("tps-monitor.min-tps", 14.5);
                int maxDrops = cfg.getInt("tps-monitor.consecutive-drops", 4);
                int emergencySec = cfg.getInt("tps-monitor.countdown-seconds", 120);

                tpsTask = SchedulerAdapter.runTimer(plugin, () -> {
                    if (System.currentTimeMillis() - enableTimestampMs < graceMs) {
                        return;
                    }
                    try {
                        double[] tps = (double[]) getTpsMethod.invoke(null);
                        if (tps[0] < minTps) {
                            if (++lowTpsDrops >= maxDrops && manualCountdown < 0) {
                                plugin.getLogger().severe("[TPS Watchdog] Critical TPS drop (" + String.format("%.2f", tps[0]) + "). Starting emergency restart.");
                                setCountdown(emergencySec);
                                lowTpsDrops = 0;
                            }
                        } else {
                            lowTpsDrops = 0;
                        }
                    } catch (Exception ignored) {
                    }
                }, period, period);
            }
        }
    }

    public void stop() {
        if (mainTask != null) {
            mainTask.cancel();
            mainTask = null;
        }
        if (tpsTask != null) {
            tpsTask.cancel();
            tpsTask = null;
        }
        hideBar();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        if (!barVisible) return;
        if (TextAdapter.supportsAdventure() && adventureBar != null) {
            event.getPlayer().showBossBar(adventureBar);
        } else if (bukkitBar != null) {
            bukkitBar.addPlayer(event.getPlayer());
        }
    }

    public void setCountdown(int seconds) {
        this.manualCountdown = seconds;
        this.maxBarSeconds = Math.max(seconds, 1);
        sendDiscordHook("timer-started", formatTime(seconds), "color-warning");
    }

    public void addDelay(int seconds) {
        int current = getSecondsLeft();
        setCountdown((current > 0 ? current : 0) + seconds);
    }

    public void cancelCountdown() {
        this.manualCountdown = -1;
        this.delaysPerformed = 0;
        hideBar();
    }

    private void tick() {
        int left = getSecondsLeft();
        if (left < 0) return;

        if (smartDelayEnabled && left == 10 && delaysPerformed < maxDelays) {
            int activeOnline = AfkHook.getActiveOnlineCount(ignoreAfkPlayers);
            if (activeOnline >= minPlayersDelay) {
                delaysPerformed++;
                setCountdown(delaySec + 10);
                TextAdapter.broadcast(plugin.msg("delayed", formatTime(delaySec)));
                return;
            }
        }

        if (left == 0) {
            executeRestart();
            return;
        }

        String timeStr = formatTime(left);

        if (fallbackEnabled && left == fallbackSec) {
            sendToFallback();
        }

        if (intervals.contains(left)) {
            TextAdapter.broadcast(plugin.msg("broadcast", timeStr));
            if (soundsEnabled && tickSound != null) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    player.playSound(player.getLocation(), tickSound, tickVol, tickPitch);
                }
            }
        }

        if (left <= 15) {
            TextAdapter.sendActionBarToAll(plugin.msg("actionbar", timeStr));
        }

        if (titleEnabled && left <= titleFrom) {
            TextAdapter.sendTitleToAll(
                    plugin.msg("title.main", timeStr),
                    plugin.msg("title.sub", timeStr)
            );
        }

        if (barEnabled && left <= barFrom) {
            updateBar(left, timeStr);
        } else if (barVisible) {
            hideBar();
        }

        if (manualCountdown > 0) {
            manualCountdown--;
        }
    }

    private void updateBar(int left, String timeStr) {
        float progress = Math.max(0.0f, Math.min(1.0f, (float) left / maxBarSeconds));
        String rawTitle = plugin.msg("bossbar", timeStr);

        if (TextAdapter.supportsAdventure() && adventureBar != null) {
            adventureBar.name(TextAdapter.parseAdventure(rawTitle));
            adventureBar.progress(progress);
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.showBossBar(adventureBar);
            }
        } else if (bukkitBar != null) {
            if (!bukkitBar.isVisible()) {
                Bukkit.getOnlinePlayers().forEach(bukkitBar::addPlayer);
                bukkitBar.setVisible(true);
            }
            bukkitBar.setTitle(TextAdapter.parseLegacy(rawTitle));
            bukkitBar.setProgress(progress);
        }
        barVisible = true;
    }

    private void hideBar() {
        if (!barVisible) return;
        if (TextAdapter.supportsAdventure() && adventureBar != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.hideBossBar(adventureBar);
            }
        } else if (bukkitBar != null) {
            bukkitBar.setVisible(false);
            bukkitBar.removeAll();
        }
        barVisible = false;
    }

    public int getSecondsLeft() {
        if (manualCountdown >= 0) return manualCountdown;
        if (schedule.isEmpty()) return -1;

        LocalDateTime now = LocalDateTime.now();
        long min = Long.MAX_VALUE;
        for (LocalTime time : schedule) {
            LocalDateTime target = now.with(time);
            if (!target.isAfter(now)) {
                target = target.plusDays(1);
            }
            min = Math.min(min, Duration.between(now, target).getSeconds());
        }
        int result = (int) min;
        if (result == barFrom) {
            maxBarSeconds = barFrom;
        }
        return result;
    }

    private void sendToFallback() {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(b)) {
            out.writeUTF("Connect");
            out.writeUTF(fallbackServer);
        } catch (IOException ignored) {
            return;
        }

        byte[] data = b.toByteArray();
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendPluginMessage(plugin, "BungeeCord", data);
        }
    }

    private void executeRestart() {
        int activeOnline = AfkHook.getActiveOnlineCount(ignoreAfkPlayers);
        stop();

        sendDiscordHook("restarting-now", formatTime(0), "color-restart", activeOnline);

        if (soundsEnabled && finalSound != null) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                player.playSound(player.getLocation(), finalSound, finalVol, finalPitch);
            }
        }

        preCommands.forEach(cmd -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd));
        TextAdapter.kickAll(plugin.msg("kick-message", formatTime(0)));

        SchedulerAdapter.runLater(plugin, Bukkit::shutdown, 10L);
    }

    private void sendDiscordHook(String section, String time, String colorKey) {
        sendDiscordHook(section, time, colorKey, AfkHook.getActiveOnlineCount(ignoreAfkPlayers));
    }

    private void sendDiscordHook(String section, String time, String colorKey, int online) {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("discord-webhook.enabled", false)) return;
        if (section.equals("timer-started") && !cfg.getBoolean("discord-webhook.notify-on-start", true)) return;
        if (section.equals("restarting-now") && !cfg.getBoolean("discord-webhook.notify-on-restart", true)) return;

        var msgCfg = plugin.getMessagesConfig();
        String url = cfg.getString("discord-webhook.url", "");
        String user = msgCfg.getString("discord.username", "StarRestart");
        int color = msgCfg.getInt("discord." + colorKey, 16753920);
        String title = msgCfg.getString("discord." + section + ".title", "");
        String desc = msgCfg.getString("discord." + section + ".description", "")
                .replace("{time}", time)
                .replace("{online}", String.valueOf(online));

        WebhookSender.sendEmbedAsync(url, user, title, desc, color);
    }

    public String formatTime(int sec) {
        var msgCfg = plugin.getMessagesConfig();
        String hUnit = msgCfg.getString("time-format.hours", "h ");
        String mUnit = msgCfg.getString("time-format.minutes", "m ");
        String sUnit = msgCfg.getString("time-format.seconds", "s");

        int h = sec / 3600;
        int m = (sec % 3600) / 60;
        int s = sec % 60;
        StringBuilder sb = new StringBuilder();
        if (h > 0) sb.append(h).append(hUnit);
        if (m > 0) sb.append(m).append(mUnit);
        if (s > 0 || sb.length() == 0) sb.append(s).append(sUnit);
        return sb.toString().trim();
    }

    private Method findTpsMethod() {
        try {
            return Bukkit.class.getMethod("getTPS");
        } catch (Exception e) {
            return null;
        }
    }

    private Sound parseSound(String name) {
        try {
            return Sound.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            plugin.getLogger().warning("Unknown sound in sounds.yml: " + name);
            return null;
        }
    }
}
