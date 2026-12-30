package my.soroksorok.build;

import my.soroksorok.Msg;
import my.soroksorok.SorokPlugin;
import my.soroksorok.arena.Arena;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.TileState;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class MapBuilder {
    private static final int TOTAL = Blueprint.W * Blueprint.H * Blueprint.L;
    private final SorokPlugin plugin;
    private final NamespacedKey tag;
    private boolean busy;

    public MapBuilder(SorokPlugin plugin) {
        this.plugin = plugin;
        this.tag = new NamespacedKey(plugin, "decor");
    }

    public boolean busy() { return busy; }

    private File undoFile() { return new File(plugin.getDataFolder(), "undo.dat.gz"); }

    private static Block at(Location o, int i) {
        return o.getWorld().getBlockAt(o.getBlockX() + i % Blueprint.W,
                o.getBlockY() + i / (Blueprint.W * Blueprint.L),
                o.getBlockZ() + (i / Blueprint.W) % Blueprint.L);
    }

    private static Location spot(Location o, Blueprint.Spot s) {
        return o.clone().add(s.x() + 0.5, s.y(), s.z() + 0.5);
    }

    public void build(Player admin) {
        if (busy) { Msg.send(admin, "&cPembinaan sedang berjalan!"); return; }
        if (undoFile().exists()) { Msg.send(admin, "&cPeta lama masih ada. Guna &e/sorok undomap &cdahulu."); return; }
        World w = admin.getWorld();
        Location feet = admin.getLocation();
        Location o = new Location(w, feet.getBlockX() + 2, feet.getBlockY() - 1, feet.getBlockZ() + 2);
        if (o.getBlockY() < w.getMinHeight() || o.getBlockY() + Blueprint.H >= w.getMaxHeight()) {
            Msg.send(admin, "&cKetinggian ini tidak sesuai."); return;
        }

        // Snapshot first, so an interrupted build can still be undone.
        List<String> before = new ArrayList<>(TOTAL);
        for (int i = 0; i < TOTAL; i++) {
            Block b = at(o, i);
            if (b.getState() instanceof TileState) {
                Msg.send(admin, "&cAda peti atau blok berdata di kawasan ini (" + b.getX() + ", " + b.getY() + ", " + b.getZ() + "). Pilih tapak lain.");
                return;
            }
            before.add(b.getBlockData().getAsString());
        }
        plugin.getDataFolder().mkdirs();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(undoFile())))) {
            out.writeUTF(Arena.encode(o));
            for (String s : before) out.writeUTF(s);
        } catch (IOException e) {
            undoFile().delete();
            Msg.send(admin, "&cGagal simpan undo: " + e.getMessage());
            return;
        }

        Blueprint bp = new Blueprint();
        Msg.send(admin, "&eMembina Rumah Agam Misteri...");
        batch(i -> at(o, i).setBlockData(bp.get(i % Blueprint.W, i / (Blueprint.W * Blueprint.L),
                (i / Blueprint.W) % Blueprint.L), false), () -> {
            decorate(o);
            configure(o, feet);
            Msg.send(admin, "&aSiap! Arena sudah dikonfigurasi. Ajak pemain &e/sorok join&a, kemudian &e/sorok start&a.");
        });
    }

    public void undo(CommandSender sender) {
        if (busy) { Msg.send(sender, "&cTunggu kerja semasa selesai."); return; }
        if (!undoFile().exists()) { Msg.send(sender, "&cTiada peta untuk dibuang."); return; }
        List<String> blocks = new ArrayList<>(TOTAL);
        Location o;
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new FileInputStream(undoFile())))) {
            o = Arena.decode(in.readUTF());
            for (int i = 0; i < TOTAL; i++) blocks.add(in.readUTF());
        } catch (IOException e) {
            Msg.send(sender, "&cFail undo rosak: " + e.getMessage()); return;
        }
        if (o == null) { Msg.send(sender, "&cDunia asal belum dimuatkan."); return; }
        removeDecor(o); // before the walls go, so nothing drops
        batch(i -> at(o, i).setBlockData(Bukkit.createBlockData(blocks.get(i)), false), () -> {
            undoFile().delete();
            for (String key : new String[]{"pos1", "pos2", "seeker", "cage"}) plugin.arena().set(key, null);
            plugin.arena().setHiderSpawns(List.of());
            Msg.send(sender, "&aKawasan asal sudah dipulihkan.");
        });
    }

    private void batch(IntConsumer step, Runnable done) {
        busy = true;
        int perTick = Math.max(100, plugin.getConfig().getInt("build.blocks-per-tick", 1500));
        new BukkitRunnable() {
            int i;
            @Override public void run() {
                for (int n = 0; n < perTick && i < TOTAL; n++) step.accept(i++);
                if (i >= TOTAL) {
                    cancel();
                    busy = false;
                    done.run();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private void decorate(Location o) {
        World w = o.getWorld();
        for (Blueprint.Spot s : Blueprint.PAINTINGS) {
            Block opening = w.getBlockAt(o.getBlockX() + s.x(), o.getBlockY() + s.y(), o.getBlockZ() + s.z());
            Block support = opening.getRelative(BlockFace.EAST);
            var old = support.getBlockData();
            // A painting needs a wall while spawning; ProtectionListener keeps it up afterwards.
            support.setType(Material.STONE, false);
            opening.setType(Material.AIR, false);
            try {
                w.spawn(opening.getLocation(), Painting.class, p -> {
                    p.setFacingDirection(BlockFace.WEST, true);
                    p.setArt(Art.KEBAB, true);
                    p.getPersistentDataContainer().set(tag, PersistentDataType.BYTE, (byte) 1);
                });
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Lukisan gagal diletak: " + e.getMessage());
            }
            support.setBlockData(old, false);
        }
        for (Blueprint.Spot s : Blueprint.STANDS) {
            w.spawn(spot(o, s), ArmorStand.class, a -> {
                a.setArms(true);
                a.setBasePlate(false);
                a.getEquipment().setHelmet(new org.bukkit.inventory.ItemStack(Material.LEATHER_HELMET));
                a.getEquipment().setChestplate(new org.bukkit.inventory.ItemStack(Material.LEATHER_CHESTPLATE));
                a.getPersistentDataContainer().set(tag, PersistentDataType.BYTE, (byte) 1);
            });
        }
    }

    private void removeDecor(Location o) {
        for (int cx = o.getBlockX() >> 4; cx <= (o.getBlockX() + Blueprint.W) >> 4; cx++)
            for (int cz = o.getBlockZ() >> 4; cz <= (o.getBlockZ() + Blueprint.L) >> 4; cz++)
                for (Entity e : o.getWorld().getChunkAt(cx, cz).getEntities())
                    if (e.getPersistentDataContainer().has(tag, PersistentDataType.BYTE)) e.remove();
    }

    private void configure(Location o, Location lobby) {
        Arena a = plugin.arena();
        a.set("pos1", o);
        a.set("pos2", o.clone().add(Blueprint.W - 1, Blueprint.H - 1, Blueprint.L - 1));
        a.set("cage", o);
        a.set("seeker", spot(o, new Blueprint.Spot(25, 1, 25)));
        a.setHiderSpawns(Blueprint.HIDER_SPAWNS.stream().map(s -> spot(o, s)).toList());
        if (a.get("lobby") == null) a.set("lobby", lobby);
    }

    /** Opens (air) or restores the seeker cage of a generated map. */
    public void setCage(boolean closed) {
        Location o = plugin.arena().get("cage");
        if (o == null) return;
        Blueprint bp = closed ? new Blueprint() : null;
        for (Blueprint.Spot s : Blueprint.cageSpots()) {
            Block b = o.getWorld().getBlockAt(o.getBlockX() + s.x(), o.getBlockY() + s.y(), o.getBlockZ() + s.z());
            if (closed) b.setBlockData(bp.get(s.x(), s.y(), s.z()), false);
            else b.setType(Material.AIR, false);
        }
    }
}
