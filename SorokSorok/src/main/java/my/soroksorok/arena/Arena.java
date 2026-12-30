package my.soroksorok.arena;

import my.soroksorok.SorokPlugin;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.ArrayList;
import java.util.List;

/** Reads and writes arena positions in config.yml. */
public final class Arena {
    private final SorokPlugin plugin;

    public Arena(SorokPlugin plugin) { this.plugin = plugin; }

    public static String encode(Location l) {
        return l.getWorld().getName() + "," + l.getX() + "," + l.getY() + "," + l.getZ() + "," + l.getYaw() + "," + l.getPitch();
    }

    public static Location decode(String s) {
        if (s == null) return null;
        String[] p = s.split(",");
        World w = Bukkit.getWorld(p[0]);
        if (w == null) return null;
        return new Location(w, Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]),
                Float.parseFloat(p[4]), Float.parseFloat(p[5]));
    }

    public Location get(String key) { return decode(plugin.getConfig().getString("arena." + key)); }

    public void set(String key, Location l) {
        plugin.getConfig().set("arena." + key, l == null ? null : encode(l));
        plugin.saveConfig();
    }

    public List<Location> hiderSpawns() {
        List<Location> out = new ArrayList<>();
        for (String s : plugin.getConfig().getStringList("arena.hider-spawns")) {
            Location l = decode(s);
            if (l != null) out.add(l);
        }
        return out;
    }

    public void setHiderSpawns(List<Location> spawns) {
        plugin.getConfig().set("arena.hider-spawns", spawns.stream().map(Arena::encode).toList());
        plugin.saveConfig();
    }

    public boolean ready() {
        return get("pos1") != null && get("pos2") != null && get("seeker") != null && !hiderSpawns().isEmpty();
    }

    public boolean contains(Location l) {
        Location a = get("pos1"), b = get("pos2");
        if (a == null || b == null || !a.getWorld().equals(l.getWorld())) return false;
        return between(l.getBlockX(), a.getBlockX(), b.getBlockX())
                && between(l.getBlockY(), a.getBlockY(), b.getBlockY())
                && between(l.getBlockZ(), a.getBlockZ(), b.getBlockZ());
    }

    private static boolean between(int v, int a, int b) { return v >= Math.min(a, b) && v <= Math.max(a, b); }

    /** Floor number 1-3, counted from the lowest corner. */
    public int floorOf(Location l) {
        Location a = get("pos1"), b = get("pos2");
        if (a == null || b == null) return 1;
        int y = l.getBlockY() - Math.min(a.getBlockY(), b.getBlockY());
        return y < 8 ? 1 : y < 15 ? 2 : 3;
    }
}
