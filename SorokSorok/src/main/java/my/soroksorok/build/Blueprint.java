package my.soroksorok.build;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The mansion in local coordinates: x,z 0..49 and y 0..22. */
public final class Blueprint {
    public static final int W = 50, H = 23, L = 50;

    public record Spot(int x, int y, int z) {}

    public static final List<Spot> HIDER_SPAWNS = List.of(
            new Spot(10, 1, 12), new Spot(40, 1, 12), new Spot(10, 1, 41), new Spot(40, 1, 40),
            new Spot(20, 1, 8), new Spot(29, 1, 40), new Spot(10, 8, 5), new Spot(40, 8, 8),
            new Spot(12, 8, 41), new Spot(37, 8, 41), new Spot(10, 15, 10), new Spot(40, 15, 40));
    public static final List<Spot> PAINTINGS = List.of(new Spot(47, 1, 37), new Spot(47, 1, 41));
    public static final List<Spot> STANDS = List.of(
            new Spot(6, 8, 36), new Spot(13, 8, 46), new Spot(45, 8, 36), new Spot(36, 8, 46), new Spot(42, 15, 9));

    private final BlockData[] data = new BlockData[W * H * L];

    public Blueprint() {
        Arrays.fill(data, Material.AIR.createBlockData());
        shell();
        floors();
        dining();
        kitchen();
        maze();
        cellar();
        library();
        bedrooms();
        balcony();
        attic();
        ladders();
        chute(14, 14);
        chute(34, 34);
        cage(this);
        for (Spot s : HIDER_SPAWNS) {
            set(s.x, s.y, s.z, Material.AIR);
            set(s.x, s.y + 1, s.z, Material.AIR);
        }
        lighting();
        connect();
    }

    public BlockData get(int x, int y, int z) { return data[(y * L + z) * W + x]; }

    private void set(int x, int y, int z, Material m) { set(x, y, z, m, ""); }

    private void set(int x, int y, int z, Material m, String states) {
        if (x < 0 || x >= W || y < 0 || y >= H || z < 0 || z >= L) return;
        data[(y * L + z) * W + x] = states.isEmpty() ? m.createBlockData() : Bukkit.createBlockData(m, "[" + states + "]");
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Material m) {
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++) set(x, y, z, m);
    }

    private static Material chain() {
        Material m = Material.matchMaterial("IRON_CHAIN"); // renamed in newer versions
        return m != null ? m : Material.matchMaterial("CHAIN");
    }

    private void shell() {
        fill(0, 0, 0, 49, 0, 49, Material.DEEPSLATE_TILES);
        for (int y = 1; y <= 20; y++) {
            Material m = y <= 6 ? Material.STONE_BRICKS : y % 7 == 0 ? Material.DARK_OAK_PLANKS : Material.DEEPSLATE_TILES;
            for (int i = 0; i < 50; i++) {
                set(i, y, 0, m);
                set(i, y, 49, m);
                set(0, y, i, m);
                set(49, y, i, m);
            }
            for (int i = 0; i < 50; i += 7) {
                set(i, y, 0, Material.DARK_OAK_LOG);
                set(i, y, 49, Material.DARK_OAK_LOG);
                set(0, y, i, Material.DARK_OAK_LOG);
                set(49, y, i, Material.DARK_OAK_LOG);
            }
        }
        // Stepped tinted glass dome. Each step overlaps sideways, so there are no gaps.
        for (int x = 0; x < 50; x++)
            for (int z = 0; z < 50; z++) {
                int edge = Math.min(Math.min(x, 49 - x), Math.min(z, 49 - z));
                set(x, 20 + Math.min(2, (edge + 5) / 7), z, Material.TINTED_GLASS);
            }
    }

    private void floors() {
        fill(1, 7, 1, 48, 7, 48, Material.SPRUCE_PLANKS);
        fill(1, 14, 1, 48, 14, 48, Material.DARK_OAK_PLANKS);
        fill(17, 7, 17, 31, 7, 31, Material.AIR); // atrium over the Grand Hall
        for (int base : new int[]{1, 8}) {
            for (int i = 1; i <= 16; i++) {
                for (int y = base; y < base + 6; y++) {
                    for (int j : new int[]{i, 48 - i + 1}) {
                        set(16, y, j, Material.STONE_BRICKS);
                        set(32, y, j, Material.STONE_BRICKS);
                        set(j, y, 16, Material.STONE_BRICKS);
                        set(j, y, 32, Material.STONE_BRICKS);
                    }
                }
            }
            for (int[] d : new int[][]{{16, 8}, {32, 8}, {16, 40}, {32, 40}}) fill(d[0], base, d[1], d[0], base + 2, d[1] + 1, Material.AIR);
            for (int[] d : new int[][]{{8, 16}, {40, 16}, {8, 32}, {40, 32}}) fill(d[0], base, d[1], d[0] + 1, base + 2, d[1], Material.AIR);
        }
        for (int x : new int[]{16, 32})
            for (int z : new int[]{16, 32}) fill(x, 1, z, x, 13, z, Material.DARK_OAK_LOG);
    }

    /** NW ground floor: long tables, fireplace with a climbable chimney, pots. */
    private void dining() {
        for (int x : new int[]{4, 11}) {
            for (int z = 6; z <= 12; z++) set(x, 2, z, Material.OAK_SLAB, "type=top");
            set(x, 1, 6, Material.OAK_FENCE);
            set(x, 1, 12, Material.OAK_FENCE);
            for (int z = 7; z <= 11; z += 2) {
                set(x - 1, 1, z, Material.OAK_STAIRS, "facing=west");
                set(x + 1, 1, z, Material.OAK_STAIRS, "facing=east");
            }
        }
        fill(6, 1, 1, 10, 4, 1, Material.BRICKS);
        fill(7, 1, 2, 9, 13, 2, Material.BRICKS);
        fill(8, 1, 1, 8, 13, 1, Material.BRICKS);
        fill(8, 2, 3, 8, 13, 3, Material.BRICKS);
        fill(8, 1, 3, 8, 1, 3, Material.AIR);
        fill(8, 8, 3, 8, 9, 3, Material.AIR);
        for (int y = 1; y <= 9; y++) set(8, y, 2, Material.LADDER, "facing=south");
        set(7, 1, 3, Material.CAMPFIRE, "lit=false");
        set(9, 1, 3, Material.CAMPFIRE, "lit=false");
        for (int x : new int[]{1, 2, 14, 15}) set(x, 1, 1, Material.DECORATED_POT);
    }

    /** NE ground floor: furnaces, smokers, cauldrons, composters with lids. */
    private void kitchen() {
        for (int x = 35; x <= 46; x++)
            set(x, 1, 1, x % 3 == 0 ? Material.SMOKER : x % 3 == 1 ? Material.FURNACE : Material.BARREL, "facing=" + (x % 3 == 2 ? "up" : "south"));
        for (int x = 36; x <= 45; x += 3) set(x, 1, 6, Material.CAULDRON);
        for (int x = 36; x <= 45; x += 3) {
            set(x, 1, 10, Material.COMPOSTER);
            set(x, 2, 10, Material.OAK_TRAPDOOR, "half=top");
        }
        for (int z = 3; z <= 13; z += 2) set(48, 1, z, Material.BARREL, "facing=west");
    }

    /** SW ground floor: leaf maze, fountain, hollow tree trunks. */
    private void maze() {
        String[] rows = {
                "...............",
                ".LLL.LLLLL.LLL.",
                ".L.....L.....L.",
                ".L.LLL.L.LLL.L.",
                "...L.......L...",
                ".LLL.......LLL.",
                ".....WWW.......",
                ".LL..WwW..LL.L.",
                ".L...WWW...L.L.",
                ".L.L.......L...",
                "...LLL.L.LLL.L.",
                ".L.....L.....L.",
                ".LLLLL.LLLL.LL.",
                "...............",
                "..............."};
        for (int dz = 0; dz < rows.length; dz++)
            for (int dx = 0; dx < 15; dx++) {
                int x = 1 + dx, z = 34 + dz;
                char ch = rows[dz].charAt(dx);
                Material leaf = (dx + dz) % 4 == 0 ? Material.AZALEA_LEAVES : Material.OAK_LEAVES;
                if (ch == 'L') for (int y = 1; y <= 3; y++) set(x, y, z, leaf, "persistent=true");
                if (ch == 'W') set(x, 1, z, Material.MOSSY_STONE_BRICKS);
                if (ch == 'w') set(x, 1, z, Material.WATER);
                if (ch != 'w' && ch != 'W') set(x, 0, z, Material.MOSS_BLOCK);
            }
        for (int[] t : new int[][]{{3, 47}, {13, 47}}) {
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (dx != 0 || dz != 0) fill(t[0] + dx, 1, t[1] + dz, t[0] + dx, 3, t[1] + dz, Material.OAK_LOG);
            fill(t[0], 1, t[1], t[0], 3, t[1], Material.AIR);
            set(t[0], 1, t[1] - 1, Material.AIR);
        }
    }

    /** SE ground floor: crates, hay, cobwebs, secret pockets. */
    private void cellar() {
        for (int x = 35; x <= 44; x += 3)
            for (int z = 36; z <= 46; z += 4) {
                fill(x, 1, z, x + 1, 2, z, Material.BARREL);
                set(x, 1, z + 1, Material.HAY_BLOCK);
                set(x + 1, 3, z, Material.COBWEB);
            }
        fill(47, 1, 35, 48, 6, 47, Material.STONE_BRICKS);
        for (int z : new int[]{37, 41, 45}) {
            set(48, 1, z, Material.AIR);
            set(47, 1, z, Material.AIR);
        }
        set(47, 1, 45, Material.RED_BANNER, "rotation=4");
    }

    /** Floor 2 west side: bookshelf aisles and the secret corridor to the bedroom. */
    private void library() {
        for (int z = 4; z <= 13; z += 3) fill(5, 8, z, 12, 11, z, Material.BOOKSHELF);
        fill(2, 8, 7, 2, 13, 41, Material.BOOKSHELF);
        fill(1, 10, 7, 1, 10, 41, Material.SPRUCE_PLANKS);
        fill(1, 8, 7, 1, 9, 7, Material.BOOKSHELF);
        fill(1, 8, 41, 1, 9, 41, Material.BOOKSHELF);
        fill(1, 8, 8, 1, 9, 40, Material.AIR);
        for (int z : new int[]{10, 38}) {
            set(2, 8, z, Material.SPRUCE_TRAPDOOR, "facing=west,open=true,half=bottom");
            set(2, 9, z, Material.SPRUCE_TRAPDOOR, "facing=west,open=true,half=top");
        }
        for (int z = 12; z <= 36; z += 6) set(1, 9, z, Material.GLOW_LICHEN, "west=true");
        // NE study
        for (int x = 36; x <= 45; x += 3) {
            set(x, 8, 4, Material.SPRUCE_SLAB, "type=top");
            set(x, 8, 5, Material.SPRUCE_STAIRS, "facing=south");
            fill(x, 8, 1, x, 11, 1, Material.BOOKSHELF);
        }
        set(40, 8, 10, Material.LECTERN);
    }

    /** Four-poster beds (crouch underneath) and Spruce Door wardrobes. */
    private void bedrooms() {
        for (int[] b : new int[][]{{8, 38}, {8, 44}, {41, 38}, {41, 44}}) {
            int x = b[0], z = b[1];
            set(x, 9, z, Material.RED_BED, "facing=east,part=foot");
            set(x + 1, 9, z, Material.RED_BED, "facing=east,part=head");
            for (int px : new int[]{x - 1, x + 2}) {
                for (int pz : new int[]{z - 1, z + 1}) fill(px, 8, pz, px, 10, pz, Material.DARK_OAK_FENCE);
            }
            fill(x - 1, 11, z - 1, x + 2, 11, z + 1, Material.DARK_OAK_SLAB);
        }
        for (int[] w : new int[][]{{4, 47}, {12, 34}, {46, 47}, {36, 34}}) {
            int x = w[0], z = w[1], front = z > 40 ? z - 1 : z + 1;
            fill(x - 1, 8, z - 1, x + 1, 10, z + 1, Material.SPRUCE_PLANKS);
            fill(x, 8, z, x, 9, z, Material.AIR);
            String facing = front < z ? "south" : "north";
            set(x, 8, front, Material.SPRUCE_DOOR, "half=lower,facing=" + facing);
            set(x, 9, front, Material.SPRUCE_DOOR, "half=upper,facing=" + facing);
        }
    }

    private void balcony() {
        for (int i = 17; i <= 31; i++) {
            if (i % 5 == 0) continue; // gaps to jump through
            set(16, 8, i, Material.DARK_OAK_FENCE);
            set(32, 8, i, Material.DARK_OAK_FENCE);
            set(i, 8, 16, Material.DARK_OAK_FENCE);
            set(i, 8, 32, Material.DARK_OAK_FENCE);
        }
        for (int x : new int[]{19, 29})
            for (int z : new int[]{20, 30}) {
                for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                    set(x + d[0], 7, z + d[1], Material.DARK_OAK_SLAB, "type=top");
                for (int y = 8; y <= 13; y++) set(x, y, z, chain(), "axis=y");
                set(x + 1, 8, z, Material.LANTERN);
            }
    }

    private void attic() {
        for (int x = 6; x <= 42; x += 6) {
            fill(x, 19, 1, x, 19, 48, Material.DARK_OAK_LOG);
            for (int z : new int[]{12, 36}) fill(x, 15, z, x, 18, z, Material.DARK_OAK_FENCE);
            for (int z = 6; z <= 42; z += 12) {
                set(x, 18, z, chain(), "axis=y");
                set(x, 17, z, Material.LANTERN, "hanging=true");
            }
        }
        for (int x = 4; x <= 44; x += 8)
            for (int z = 5; z <= 45; z += 10) {
                fill(x, 15, z, x + 1, 15, z + 1, Material.BARREL);
                set(x, 16, z, Material.BARREL);
                set(x + 2, 15, z, Material.COBWEB);
            }
    }

    private void ladders() {
        for (int x = 24; x <= 25; x++)
            for (int y = 1; y <= 14; y++) {
                set(x, y, 1, Material.LADDER, "facing=south");
                set(x, y, 48, Material.LADDER, "facing=north");
            }
    }

    /** One-way drop from the attic onto hay on the ground floor. */
    private void chute(int cx, int cz) {
        fill(cx - 1, 8, cz - 1, cx + 1, 13, cz + 1, Material.DARK_OAK_PLANKS);
        fill(cx, 1, cz, cx, 13, cz, Material.AIR);
        set(cx, 0, cz, Material.HAY_BLOCK);
        set(cx, 14, cz, Material.OAK_TRAPDOOR, "half=top");
        fill(cx, 15, cz, cx, 16, cz, Material.AIR);
    }

    /** Cage blocks, also used on their own to restore the cage after a match. */
    public static void cage(Blueprint b) {
        for (Spot s : cageSpots()) {
            boolean window = s.y == 2 && (s.x == 25 || s.z == 25);
            b.set(s.x, s.y, s.z, window ? Material.IRON_BARS : Material.TINTED_GLASS);
        }
    }

    public static List<Spot> cageSpots() {
        List<Spot> out = new ArrayList<>();
        for (int x = 23; x <= 27; x++)
            for (int z = 23; z <= 27; z++)
                for (int y = 1; y <= 5; y++)
                    if (y == 5 || x == 23 || x == 27 || z == 23 || z == 27) out.add(new Spot(x, y, z));
        return out;
    }

    private void lighting() {
        for (int y : new int[]{0, 7, 14})
            for (int x = 2; x < 49; x += 5)
                for (int z = 2; z < 49; z += 5) {
                    Material floor = get(x, y, z).getMaterial();
                    boolean plain = floor == Material.DEEPSLATE_TILES || floor == Material.SPRUCE_PLANKS
                            || floor == Material.DARK_OAK_PLANKS || floor == Material.MOSS_BLOCK;
                    if (!plain) continue;
                    set(x, y, z, Material.SEA_LANTERN);
                    if (get(x, y + 1, z).getMaterial() == Material.AIR) set(x, y + 1, z, Material.RED_CARPET);
                }
    }

    /** Joins fences and bars by hand because blocks are placed without physics. */
    private void connect() {
        BlockFace[] faces = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
        for (int x = 1; x < 49; x++)
            for (int y = 1; y < 20; y++)
                for (int z = 1; z < 49; z++) {
                    Material m = get(x, y, z).getMaterial();
                    if (!(m == Material.IRON_BARS || m.name().endsWith("_FENCE"))) continue;
                    MultipleFacing f = (MultipleFacing) get(x, y, z).clone();
                    for (BlockFace face : faces) {
                        Material n = get(x + face.getModX(), y, z + face.getModZ()).getMaterial();
                        f.setFace(face, n.isOccluding() || n == m || n == Material.TINTED_GLASS);
                    }
                    data[(y * L + z) * W + x] = f;
                }
    }
}
