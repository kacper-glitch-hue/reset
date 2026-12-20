package pl.molw.reset;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MolwReset extends JavaPlugin {

    private final Tracker tracker = new Tracker();
    private ResetManager resetManager;
    private Path dataFile;

    private Set<Material> tracked = new HashSet<>();
    private Set<String> worlds = new HashSet<>();
    private boolean allWorlds = true;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getDataFolder().mkdirs();
        dataFile = getDataFolder().toPath().resolve("data.txt");

        try {
            tracker.load(dataFile);
        } catch (IOException e) {
            getLogger().warning("Nie udalo sie wczytac data.txt: " + e.getMessage());
        }
        refreshSettings();

        long interval = intervalMs();
        if (tracker.getNextReset() <= 0) {
            tracker.setNextReset(System.currentTimeMillis() + interval);
        }

        resetManager = new ResetManager(this, tracker);
        resetManager.start();

        getServer().getPluginManager().registerEvents(new TrackListener(this, tracker), this);

        MapResetCommand cmd = new MapResetCommand(this, resetManager, tracker);
        getCommand("mapreset").setExecutor(cmd);
        getCommand("mapreset").setTabCompleter(cmd);

        long autosave = Math.max(1, getConfig().getLong("autosave-minutes", 5)) * 60L * 20L;
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            if (tracker.isDirty()) saveAsync();
        }, autosave, autosave);

        getLogger().info("MolwReset wlaczony. Sledzone bloki: " + tracker.size());
    }

    @Override
    public void onDisable() {
        if (resetManager != null) resetManager.shutdown();
        try {
            Tracker.write(dataFile, tracker.snapshotLines());
        } catch (IOException e) {
            getLogger().severe("Nie udalo sie zapisac data.txt: " + e.getMessage());
        }
    }

    public long intervalMs() {
        double h = Math.max(0.01, getConfig().getDouble("interval-hours", 6));
        return (long) (h * 3_600_000L);
    }

    public void refreshSettings() {
        tracked = new HashSet<>();
        for (String s : getConfig().getStringList("blocks")) {
            Material m = Material.matchMaterial(s);
            if (m == null) getLogger().warning("Nieznany material w configu: " + s);
            else tracked.add(m);
        }
        List<String> w = getConfig().getStringList("worlds");
        allWorlds = w.isEmpty() || w.contains("*");
        worlds = new HashSet<>(w);
    }

    public void reload() {
        reloadConfig();
        refreshSettings();
        long now = System.currentTimeMillis();
        long max = now + intervalMs();
        if (tracker.getNextReset() > max) tracker.setNextReset(max);
    }

    public boolean isTracked(Material m) {
        return tracked.contains(m);
    }

    public boolean worldEnabled(String name) {
        return allWorlds || worlds.contains(name);
    }

    public void saveAsync() {
        List<String> lines = tracker.snapshotLines();
        tracker.clearDirty();
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            try {
                Tracker.write(dataFile, lines);
            } catch (IOException e) {
                getLogger().warning("Blad zapisu data.txt: " + e.getMessage());
            }
        });
    }

    public String msg(String key, String... kv) {
        String s = getConfig().getString("messages." + key, "&c[brak: messages." + key + "]");
        for (int i = 0; i + 1 < kv.length; i += 2) s = s.replace(kv[i], kv[i + 1]);
        return color(getConfig().getString("messages.prefix", "") + s);
    }

    public void send(CommandSender to, String key, String... kv) {
        to.sendMessage(msg(key, kv));
    }

    public void broadcast(String key, String... kv) {
        if (getConfig().getBoolean("broadcast", true)) Bukkit.broadcastMessage(msg(key, kv));
    }

    public static String color(String s) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', s == null ? "" : s);
    }
}
