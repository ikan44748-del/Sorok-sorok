package my.soroksorok.game;

import my.soroksorok.Msg;
import my.soroksorok.SorokPlugin;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class GameManager {
    public enum State { WAITING, HIDING, SEEKING }

    private final SorokPlugin plugin;
    private final PlayerStore store;
    private final Set<UUID> players = new LinkedHashSet<>();
    private final Set<UUID> seekers = new HashSet<>();
    private final Set<UUID> hiders = new HashSet<>();
    private final Set<UUID> spectators = ConcurrentHashMap.newKeySet(); // read by async chat
    private final Map<UUID, Integer> points = new HashMap<>();
    private final Map<Location, BlockData> toggled = new HashMap<>();
    private final Random random = new Random();
    private State state = State.WAITING;
    private BukkitTask task;
    private int ticks;

    public GameManager(SorokPlugin plugin) {
        this.plugin = plugin;
        this.store = new PlayerStore(plugin);
    }

    public State state() { return state; }
    public boolean running() { return state != State.WAITING; }
    public boolean isPlayer(Player p) { return players.contains(p.getUniqueId()); }
    public boolean isSeeker(Player p) { return seekers.contains(p.getUniqueId()); }
    public boolean isHider(Player p) { return hiders.contains(p.getUniqueId()); }
    public Set<UUID> spectators() { return spectators; }
    public PlayerStore store() { return store; }
    public void addPoints(Player p, int n) { points.merge(p.getUniqueId(), n, Integer::sum); }

    /** Remembers a door or trapdoor so it can be reset after the match. */
    public void remember(Location l, BlockData data) { toggled.putIfAbsent(l, data.clone()); }

    public void join(Player p) {
        if (isPlayer(p)) { Msg.send(p, "&eAnda sudah dalam senarai."); return; }
        if (running()) { Msg.send(p, "&cPermainan sedang berlangsung. Tunggu pusingan seterusnya!"); return; }
        if (players.size() >= plugin.getConfig().getInt("game.max-players", 12)) { Msg.send(p, "&cBilik sudah penuh!"); return; }
        if (p.isDead()) return;
        p.leaveVehicle();
        store.save(p);
        players.add(p.getUniqueId());
        Location lobby = plugin.arena().get("lobby");
        if (lobby != null) p.teleport(lobby);
        broadcast("&a" + p.getName() + " menyertai! &7(" + players.size() + " pemain)");
    }

    public void leave(Player p) {
        UUID id = p.getUniqueId();
        if (!players.contains(id)) { Msg.send(p, "&cAnda tidak menyertai permainan."); return; }
        broadcast("&e" + p.getName() + " telah keluar.");
        players.remove(id);
        seekers.remove(id);
        hiders.remove(id);
        spectators.remove(id);
        points.remove(id);
        store.restore(p);
        if (running()) {
            if (seekers.isEmpty()) end("&ePencari sudah keluar. Permainan dibatalkan.");
            else if (hiders.isEmpty()) end("&c&lPENCARI MENANG!");
        }
    }

    public void start(Player admin) {
        int min = Math.max(2, plugin.getConfig().getInt("game.min-players", 3));
        if (running()) { Msg.send(admin, "&cPermainan sudah bermula."); return; }
        if (plugin.builder().busy()) { Msg.send(admin, "&cTunggu pembinaan selesai."); return; }
        if (!plugin.arena().ready()) { Msg.send(admin, "&cArena belum lengkap. Guna &e/sorok buildmap&c."); return; }
        if (players.size() < min) { Msg.send(admin, "&cPerlu sekurang-kurangnya " + min + " pemain (kini " + players.size() + ")."); return; }

        List<Player> list = online();
        Collections.shuffle(list);
        int seekerCount = list.size() >= 7 ? 2 : 1;
        seekers.clear();
        hiders.clear();
        spectators.clear();
        points.clear();
        toggled.clear();
        for (int i = 0; i < list.size(); i++) (i < seekerCount ? seekers : hiders).add(list.get(i).getUniqueId());

        state = State.HIDING;
        ticks = plugin.getConfig().getInt("game.hide-seconds", 25) * 20;
        plugin.builder().setCage(true);
        List<Location> spawns = new ArrayList<>(plugin.arena().hiderSpawns());
        Collections.shuffle(spawns);
        List<Player> hiderList = list.subList(seekerCount, list.size());
        int n = 0;
        for (Player p : list) {
            p.getInventory().clear();
            p.setGameMode(GameMode.ADVENTURE);
            Sidebar.create(p, hiderList);
            if (isSeeker(p)) {
                p.teleport(plugin.arena().get("seeker"));
                effect(p, PotionEffectType.BLINDNESS, ticks, 0);
                effect(p, PotionEffectType.SLOWNESS, ticks, 4);
                title(p, "&c&lPENCARI", "&fTunggu dalam sangkar...");
            } else {
                p.teleport(spawns.get(n++ % spawns.size()));
                PlayerStore.setScale(p, 0.6);
                p.getInventory().addItem(Items.SMOKE.create(), Items.GHOST.create(), Items.DECOY.create());
                title(p, "&a&lPENYOROK", "&fBadan anda mengecil. Cepat sorok!");
            }
        }
        broadcast("&6&lSorok-sorok bermula! &fPenyorok ada &e" + ticks / 20 + " saat &funtuk menyorok.");
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private void tick() {
        ticks--;
        if (state == State.HIDING) {
            if (ticks <= 0) beginSeeking();
            else if (ticks % 20 == 0) {
                for (Player p : online()) p.sendActionBar(Msg.c("&eMenyorok: &f" + ticks / 20 + " saat"));
                updateBoards();
            }
            return;
        }
        if (ticks <= 0) { win(false); return; }
        if (ticks % 10 == 0) heartbeat();
        if (ticks % 20 != 0) return;

        int left = ticks / 20;
        int elapsed = plugin.getConfig().getInt("game.seek-seconds", 240) - left;
        for (Player p : online()) if (isHider(p)) addPoints(p, 1);
        if (elapsed > 0 && elapsed % 60 == 0) clue();
        if (left == 45) {
            broadcast("&4&lSAAT GENTING! &cPencari kini lebih laju dan ada radar!");
            for (Player p : online()) {
                title(p, "&4&lSAAT GENTING!", "&c45 saat terakhir");
                if (isSeeker(p)) {
                    effect(p, PotionEffectType.SPEED, ticks, 1);
                    p.getInventory().addItem(Items.RADAR.create());
                }
            }
        }
        if (left <= 45 && (45 - left) % 5 == 0) radar();
        updateBoards();
    }

    private void beginSeeking() {
        state = State.SEEKING;
        ticks = plugin.getConfig().getInt("game.seek-seconds", 240) * 20;
        plugin.builder().setCage(false);
        for (Player p : online()) {
            if (isSeeker(p)) {
                PlayerStore.clearEffects(p);
                effect(p, PotionEffectType.SPEED, ticks, 0);
                p.getInventory().addItem(Items.STICK.create());
                title(p, "&c&lCARI MEREKA!", "&fPukul sekali untuk tangkap");
            } else title(p, "&e&lPENCARI DILEPASKAN!", "&fJangan bersuara...");
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.6f, 1.2f);
        }
        updateBoards();
    }

    private void heartbeat() {
        for (Player h : online()) {
            if (!isHider(h)) continue;
            boolean near = online().stream().anyMatch(s -> isSeeker(s) && s.getWorld().equals(h.getWorld())
                    && s.getLocation().distanceSquared(h.getLocation()) <= 36);
            if (!near) continue;
            h.playSound(h.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASEDRUM, 1f, 0.6f);
            h.sendActionBar(Msg.c("&c&lDEGUPAN JANTUNG: Pencari sangat dekat!"));
        }
    }

    private void clue() {
        List<Player> alive = online().stream().filter(this::isHider).toList();
        if (alive.isEmpty()) return;
        Player pick = alive.get(random.nextInt(alive.size()));
        broadcast("&dPetunjuk: Masih ada penyorok di &lTingkat " + plugin.arena().floorOf(pick.getLocation()) + "&d!");
    }

    private void radar() {
        for (Player s : online()) {
            if (!isSeeker(s)) continue;
            online().stream().filter(h -> isHider(h) && h.getWorld().equals(s.getWorld()))
                    .min(Comparator.comparingDouble(h -> h.getLocation().distanceSquared(s.getLocation())))
                    .ifPresent(h -> {
                        s.setCompassTarget(h.getLocation());
                        String text = "&bRadar: penyorok terdekat &f" + (int) h.getLocation().distance(s.getLocation()) + " blok";
                        s.sendActionBar(Msg.c(text));
                        Msg.send(s, text);
                    });
        }
    }

    public void capture(Player seeker, Player hider) {
        if (state != State.SEEKING || !isSeeker(seeker) || !hiders.remove(hider.getUniqueId())) return;
        spectators.add(hider.getUniqueId());
        addPoints(seeker, 100);
        PlayerStore.setScale(hider, 1.0);
        PlayerStore.clearEffects(hider);
        hider.getInventory().clear();
        hider.setGameMode(GameMode.SPECTATOR);
        title(hider, "&c&lTERTANGKAP!", "&7Anda kini penonton");
        broadcast("&c" + seeker.getName() + " &fmenangkap &e" + hider.getName() + "&f! Tinggal &a" + hiders.size() + " &fpenyorok.");
        seeker.playSound(seeker.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
        if (hiders.isEmpty()) win(true);
        else updateBoards();
    }

    private void win(boolean seekersWin) {
        if (!seekersWin) for (Player p : online()) if (isHider(p)) addPoints(p, 200);
        end(seekersWin ? "&c&lPENCARI MENANG!" : "&a&lPENYOROK MENANG!");
    }

    private void end(String headline) {
        if (task != null) task.cancel();
        state = State.WAITING;
        broadcast(headline);
        points.entrySet().stream().sorted(Map.Entry.<UUID, Integer>comparingByValue().reversed()).limit(3).forEach(e -> {
            OfflinePlayer p = Bukkit.getOfflinePlayer(e.getKey());
            broadcast("&e" + p.getName() + " &7- &f" + e.getValue() + " mata");
        });
        for (Player p : online()) {
            title(p, headline, "&fTaip /sorok join untuk main lagi");
            store.restore(p);
        }
        reset();
    }

    public void stop(Player admin) {
        if (players.isEmpty()) { Msg.send(admin, "&cTiada permainan untuk dihentikan."); return; }
        end("&ePermainan dihentikan oleh admin.");
    }

    public void shutdown() {
        if (task != null) task.cancel();
        online().forEach(store::restore);
        if (state != State.WAITING) reset();
        state = State.WAITING;
    }

    private void reset() {
        toggled.forEach((l, d) -> l.getBlock().setBlockData(d, false));
        toggled.clear();
        plugin.builder().setCage(true);
        players.clear();
        seekers.clear();
        hiders.clear();
        spectators.clear();
        points.clear();
    }

    private void updateBoards() {
        int s = ticks / 20;
        String time = String.format("%02d:%02d", s / 60, s % 60);
        for (Player p : online()) {
            String role = isSeeker(p) ? "&cPencari" : isHider(p) ? "&aPenyorok" : "&7Penonton";
            Sidebar.update(p, "&fPeranan: " + role, "&fMasa: &e" + time, "&fPenyorok hidup: &a" + hiders.size(),
                    "&fTingkat: &b" + plugin.arena().floorOf(p.getLocation()),
                    "&fMata: &6" + points.getOrDefault(p.getUniqueId(), 0));
        }
    }

    public List<Player> online() {
        return new ArrayList<>(players.stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList());
    }

    private void broadcast(String text) { online().forEach(p -> Msg.send(p, text)); }

    private static void effect(Player p, PotionEffectType type, int duration, int amplifier) {
        p.addPotionEffect(new PotionEffect(type, duration, amplifier, false, false));
    }

    private static void title(Player p, String main, String sub) {
        p.showTitle(Title.title(Msg.c(main), Msg.c(sub),
                Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(400))));
    }

    public boolean outside(Location l) { return !plugin.arena().contains(l); }
}
