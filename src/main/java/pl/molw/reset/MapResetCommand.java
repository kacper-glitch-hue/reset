package pl.molw.reset;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;

public final class MapResetCommand implements CommandExecutor, TabCompleter {

    private final MolwReset plugin;
    private final ResetManager manager;
    private final Tracker tracker;

    public MapResetCommand(MolwReset plugin, ResetManager manager, Tracker tracker) {
        this.plugin = plugin;
        this.manager = manager;
        this.tracker = tracker;
    }

    @Override
    public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String sub = a.length == 0 ? "status" : a[0].toLowerCase();
        switch (sub) {
            case "status" -> {
                if (!s.hasPermission("molwreset.status")) {
                    plugin.send(s, "no-permission");
                    return true;
                }
                if (manager.isRunning()) {
                    plugin.send(s, "resetting");
                    return true;
                }
                long left = Math.max(0, tracker.getNextReset() - System.currentTimeMillis());
                plugin.send(s, "status", "%time%", fmt(left), "%tracked%", String.valueOf(tracker.size()));
            }
            case "now" -> {
                if (!s.hasPermission("molwreset.admin")) {
                    plugin.send(s, "no-permission");
                    return true;
                }
                if (manager.isRunning()) plugin.send(s, "resetting");
                else manager.startReset();
            }
            case "reload" -> {
                if (!s.hasPermission("molwreset.admin")) {
                    plugin.send(s, "no-permission");
                    return true;
                }
                plugin.reload();
                plugin.send(s, "reloaded");
            }
            default -> plugin.send(s, "usage");
        }
        return true;
    }

    private static String fmt(long ms) {
        long sec = ms / 1000;
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long ss = sec % 60;
        if (h > 0) return h + "h " + m + "m " + ss + "s";
        if (m > 0) return m + "m " + ss + "s";
        return ss + "s";
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String alias, String[] a) {
        List<String> out = new ArrayList<>();
        if (a.length == 1) {
            for (String x : List.of("status", "now", "reload")) {
                if (x.startsWith(a[0].toLowerCase())) out.add(x);
            }
        }
        return out;
    }
}
