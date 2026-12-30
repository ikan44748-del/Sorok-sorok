package my.soroksorok.listener;

import com.destroystokyo.paper.event.player.PlayerStartSpectatingEntityEvent;
import io.papermc.paper.event.player.AsyncChatEvent;
import my.soroksorok.Msg;
import my.soroksorok.SorokPlugin;
import my.soroksorok.game.GameManager;
import my.soroksorok.game.Items;
import my.soroksorok.game.PlayerStore;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Random;

public final class GameListener implements Listener {
    private final SorokPlugin plugin;
    private final NamespacedKey smoke;
    private final Random random = new Random();

    public GameListener(SorokPlugin plugin) {
        this.plugin = plugin;
        this.smoke = new NamespacedKey(plugin, "smoke");
    }

    private GameManager game() { return plugin.game(); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(EntityDamageEvent e) {
        if (e instanceof EntityDamageByEntityEvent by) {
            if (by.getDamager() instanceof Player a && game().isPlayer(a)) {
                e.setCancelled(true);
                if (e.getEntity() instanceof Player v && game().isSeeker(a)
                        && Items.STICK.is(a.getInventory().getItemInMainHand())) game().capture(a, v);
                return;
            }
        }
        if (e.getEntity() instanceof Player p && game().isPlayer(p)) e.setCancelled(true);
    }

    @EventHandler
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        if (!game().running() || !game().isPlayer(p)) return;
        Location from = e.getFrom(), to = e.getTo();
        boolean moved = from.getX() != to.getX() || from.getZ() != to.getZ();
        boolean frozen = game().state() == GameManager.State.HIDING && game().isSeeker(p)
                && plugin.arena().get("cage") == null && moved;
        if (!frozen && !game().outside(to)) return;
        if (game().outside(from)) e.setTo(plugin.arena().get("seeker"));
        else {
            Location back = from.clone();
            back.setYaw(to.getYaw());
            back.setPitch(to.getPitch());
            e.setTo(back);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (game().running() && game().spectators().contains(e.getPlayer().getUniqueId())
                && e.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE) e.setCancelled(true);
    }

    @EventHandler
    public void onSpectate(PlayerStartSpectatingEntityEvent e) {
        if (game().spectators().contains(e.getPlayer().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        var dead = game().spectators();
        if (!dead.contains(e.getPlayer().getUniqueId())) return;
        e.viewers().removeIf(v -> v instanceof Player p && !dead.contains(p.getUniqueId()));
        e.renderer((source, name, message, viewer) ->
                Msg.c("&7[Penonton] ").append(name).append(Msg.c("&7: ")).append(message));
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!game().isPlayer(p)) return;
        Block block = e.getClickedBlock();
        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && block != null) {
            // Doors and trapdoors work; containers, beds, composters and pots do not.
            String type = block.getType().name();
            if (type.endsWith("DOOR") && block.getBlockData() instanceof Openable && game().running()) {
                game().remember(block.getLocation(), block.getBlockData());
                // Tall doors have two halves; remember both (trapdoors end in "TRAPDOOR", not "_DOOR").
                if (type.endsWith("_DOOR") && block.getBlockData() instanceof Bisected half) {
                    Block other = block.getRelative(0, half.getHalf() == Bisected.Half.TOP ? -1 : 1, 0);
                    game().remember(other.getLocation(), other.getBlockData());
                }
            } else e.setUseInteractedBlock(Event.Result.DENY);
        }
        if (e.getHand() != EquipmentSlot.HAND || !e.getAction().isRightClick() || !game().isHider(p)) return;
        if (Items.GHOST.is(e.getItem())) {
            e.setCancelled(true);
            if (p.hasCooldown(Material.FEATHER)) return;
            p.setCooldown(Material.FEATHER, 25 * 20);
            p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 5 * 20, 0, false, false));
            p.sendActionBar(Msg.c("&fAnda halimunan selama 5 saat!"));
        } else if (Items.DECOY.is(e.getItem())) {
            e.setCancelled(true);
            if (p.hasCooldown(Material.NOTE_BLOCK) || game().state() != GameManager.State.SEEKING) return;
            p.setCooldown(Material.NOTE_BLOCK, 20 * 20);
            decoy(p);
        }
    }

    private void decoy(Player p) {
        Sound[] sounds = {Sound.ENTITY_CAT_AMBIENT, Sound.BLOCK_BELL_USE, Sound.ENTITY_VILLAGER_NO,
                Sound.BLOCK_GLASS_BREAK, Sound.ENTITY_CHICKEN_HURT, Sound.BLOCK_WOODEN_DOOR_OPEN};
        Location at = null;
        for (int i = 0; i < 16 && at == null; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            Location l = p.getLocation().add(Math.cos(angle) * 8, 0, Math.sin(angle) * 8);
            if (plugin.arena().contains(l)) at = l;
        }
        if (at == null) at = p.getLocation();
        p.getWorld().playSound(at, sounds[random.nextInt(sounds.length)], 2f, 1f);
        game().addPoints(p, 50);
        p.sendActionBar(Msg.c("&dBunyi palsu dilepaskan! &6+50 mata"));
    }

    @EventHandler(ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent e) {
        if (e.getEntity() instanceof Snowball ball && ball.getShooter() instanceof Player p
                && game().isHider(p) && Items.SMOKE.is(ball.getItem()))
            ball.getPersistentDataContainer().set(smoke, PersistentDataType.BYTE, (byte) 1);
    }

    @EventHandler
    public void onHit(ProjectileHitEvent e) {
        Projectile ball = e.getEntity();
        if (!game().running() || !ball.getPersistentDataContainer().has(smoke, PersistentDataType.BYTE)) return;
        Location l = ball.getLocation();
        for (Player s : game().online())
            if (game().isSeeker(s) && s.getWorld().equals(l.getWorld()) && s.getLocation().distanceSquared(l) <= 16)
                s.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 0));
        l.getWorld().playSound(l, Sound.ENTITY_GENERIC_EXTINGUISH_FIRE, 1f, 0.8f);
        new BukkitRunnable() {
            int runs = 12;
            @Override public void run() {
                l.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, l, 25, 1.2, 0.8, 1.2, 0.005);
                if (--runs <= 0) cancel();
            }
        }.runTaskTimer(plugin, 0L, 5L);
        ball.remove();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        // Recovers belongings after a crash. No effect if nothing was saved.
        plugin.game().store().restore(e.getPlayer());
        PlayerStore.setScale(e.getPlayer(), 1.0);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        if (game().isPlayer(e.getPlayer())) game().leave(e.getPlayer());
    }
}
