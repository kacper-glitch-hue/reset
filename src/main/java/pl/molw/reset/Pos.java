package pl.molw.reset;

import org.bukkit.block.Block;

public record Pos(String world, int x, int y, int z) {
    public static Pos of(Block b) {
        return new Pos(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }

    public Pos offset(int dx, int dy, int dz) {
        return new Pos(world, x + dx, y + dy, z + dz);
    }
}
