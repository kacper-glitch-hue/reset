package pl.molw.reset;

import org.bukkit.Material;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pamieta bloki postawione przez graczy + czas nastepnego resetu. Uzywac tylko z glownego watku. */
public final class Tracker {
    private final Map<Pos, Material> map = new HashMap<>();
    private long nextReset = 0L;
    private boolean dirty = false;

    public void add(Pos p, Material m) {
        map.put(p, m);
        dirty = true;
    }

    public Material remove(Pos p) {
        Material m = map.remove(p);
        if (m != null) dirty = true;
        return m;
    }

    public Material get(Pos p) {
        return map.get(p);
    }

    public boolean contains(Pos p) {
        return map.containsKey(p);
    }

    public int size() {
        return map.size();
    }

    public List<Pos> positions() {
        return new ArrayList<>(map.keySet());
    }

    public long getNextReset() {
        return nextReset;
    }

    public void setNextReset(long t) {
        nextReset = t;
        dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void clearDirty() {
        dirty = false;
    }

    public List<String> snapshotLines() {
        List<String> out = new ArrayList<>(map.size() + 1);
        out.add("next;" + nextReset);
        for (Map.Entry<Pos, Material> e : map.entrySet()) {
            Pos p = e.getKey();
            out.add("b;" + p.world() + ";" + p.x() + ";" + p.y() + ";" + p.z() + ";" + e.getValue().name());
        }
        return out;
    }

    public static void write(Path file, List<String> lines) throws IOException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, lines, StandardCharsets.UTF_8);
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public void load(Path file) throws IOException {
        map.clear();
        if (!Files.exists(file)) return;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String[] s = line.split(";");
            try {
                if (s[0].equals("next") && s.length >= 2) {
                    nextReset = Long.parseLong(s[1]);
                } else if (s[0].equals("b") && s.length >= 6) {
                    Material m = Material.getMaterial(s[5]);
                    if (m != null) {
                        map.put(new Pos(s[1], Integer.parseInt(s[2]), Integer.parseInt(s[3]), Integer.parseInt(s[4])), m);
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        }
        dirty = false;
    }
}
