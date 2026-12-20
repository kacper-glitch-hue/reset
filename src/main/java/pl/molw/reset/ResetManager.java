package pl.molw.reset;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ResetManager {

    private final MolwReset plugin;
    private final Tracker tracker;
    private BukkitTask ticker;
    private BukkitTask worker;
    private boolean running = false;
    private boolean shuttingDown = false;
    private final Set<Integer> warned = new HashSet<>();

    public ResetManager(MolwReset plugin, Tracker tracker) {
        this.plugin = plugin;
        this.tracker = tracker;
    }

    public boolean isRunning() {
        return running;
    }

    public void start() {
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void shutdown() {
        shuttingDown = true;
        if (ticker != null) ticker.cancel();
        if (worker != null) worker.cancel();
    }

    private void tick() {
        if (running) return;
        long left = tracker.getNextReset() - System.currentTimeMillis();
        if (left <= 0) {
            startReset();
            return;
        }
        for (int min : plugin.getConfig().getIntegerList("warnings-minutes")) {
            long ms = min * 60_000L;
            if (left <= ms && left > ms - 10_000L && warned.add(min)) {
                plugin.broadcast("warning", "%minutes%", String.valueOf(min));
            }
        }
    }

    public void startReset() {
        if (running) return;
        running = true;
        warned.clear();
        plugin.broadcast("started");

        Map<String, List<Pos>> groups = new LinkedHashMap<>();
        for (Pos p : tracker.positions()) {
            groups.computeIfAbsent(p.world() + ";" + (p.x() >> 4) + ";" + (p.z() >> 4), k -> new ArrayList<>()).add(p);
        }
        Deque<List<Pos>> queue = new ArrayDeque<>(groups.values());
        int perTick = Math.max(1, plugin.getConfig().getInt("chunks-per-tick", 4));
        boolean physics = plugin.getConfig().getBoolean("apply-physics", true);
        int[] removed = {0};
        int[] pending = {0};

        worker = new BukkitRunnable() {
            @Override
            public void run() {
                int n = 0;
                while (n < perTick && !queue.isEmpty()) {
                    processGroup(queue.poll(), physics, removed, pending);
                    n++;
                }
                if (queue.isEmpty() && pending[0] == 0) {
                    cancel();
                    finish(removed[0]);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void processGroup(List<Pos> group, boolean physics, int[] removed, int[] pending) {
        Pos first = group.get(0);
        World w = Bukkit.getWorld(first.world());
        if (w == null) return; // swiat niezaladowany - wpisy zostaja na nastepny reset

        pending[0]++;
        w.getChunkAtAsync(first.x() >> 4, first.z() >> 4, false).whenComplete((chunk, err) -> {
            if (shuttingDown) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                try {
                    if (err != null) {
                        plugin.getLogger().warning("Blad ladowania chunka: " + err.getMessage());
                        return;
                    }
                    for (Pos p : group) {
                        Material expected = tracker.remove(p);
                        if (expected == null || chunk == null) continue;
                        Block b = w.getBlockAt(p.x(), p.y(), p.z());
                        if (b.getType() == expected) {
                            b.setType(Material.AIR, physics);
                            removed[0]++;
                        }
                    }
                } finally {
                    pending[0]--;
                }
            });
        });
    }

    private void finish(int count) {
        running = false;
        worker = null;
        tracker.setNextReset(System.currentTimeMillis() + plugin.intervalMs());
        warned.clear();
        plugin.saveAsync();
        plugin.broadcast("done", "%count%", String.valueOf(count));
    }
}
