package my.soroksorok.listener;

import io.papermc.paper.event.player.PlayerItemFrameChangeEvent;
import my.soroksorok.SorokPlugin;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;

public final class ProtectionListener implements Listener {
    private final SorokPlugin plugin;

    public ProtectionListener(SorokPlugin plugin) { this.plugin = plugin; }

    private boolean inside(Location l) { return plugin.arena().contains(l); }

    /** Admins in creative who are not playing may edit the arena. */
    private void guard(Player p, Location l, Cancellable e) {
        if (plugin.game().isPlayer(p)) e.setCancelled(true);
        else if (inside(l) && !(p.hasPermission("sorok.admin") && p.getGameMode() == GameMode.CREATIVE)) e.setCancelled(true);
    }

    private void lock(Player p, Cancellable e) {
        if (plugin.game().isPlayer(p)) e.setCancelled(true);
    }

    @EventHandler public void onBreak(BlockBreakEvent e) { guard(e.getPlayer(), e.getBlock().getLocation(), e); }
    @EventHandler public void onPlace(BlockPlaceEvent e) { guard(e.getPlayer(), e.getBlock().getLocation(), e); }
    @EventHandler public void onFill(PlayerBucketFillEvent e) { guard(e.getPlayer(), e.getBlock().getLocation(), e); }
    @EventHandler public void onEmpty(PlayerBucketEmptyEvent e) { guard(e.getPlayer(), e.getBlock().getLocation(), e); }
    @EventHandler public void onBurn(BlockBurnEvent e) { if (inside(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler public void onIgnite(BlockIgniteEvent e) { if (inside(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler public void onDecay(LeavesDecayEvent e) { if (inside(e.getBlock().getLocation())) e.setCancelled(true); }
    @EventHandler public void onBlockBoom(BlockExplodeEvent e) { e.blockList().removeIf(b -> inside(b.getLocation())); }
    @EventHandler public void onBoom(EntityExplodeEvent e) { e.blockList().removeIf(b -> inside(b.getLocation())); }

    @EventHandler
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getEntity() instanceof Monster && inside(e.getLocation())) e.setCancelled(true);
    }

    // Covers physics too, which keeps the paintings over the secret pockets in place.
    @EventHandler public void onHangingBreak(HangingBreakEvent e) { if (inside(e.getEntity().getLocation())) e.setCancelled(true); }

    @EventHandler
    public void onHangingPlace(HangingPlaceEvent e) {
        if (e.getPlayer() != null) guard(e.getPlayer(), e.getEntity().getLocation(), e);
    }

    @EventHandler
    public void onDecorDamage(EntityDamageEvent e) {
        if ((e.getEntity() instanceof ArmorStand || e.getEntity() instanceof Hanging) && inside(e.getEntity().getLocation()))
            e.setCancelled(true);
    }

    @EventHandler public void onStand(PlayerArmorStandManipulateEvent e) { guard(e.getPlayer(), e.getRightClicked().getLocation(), e); }
    @EventHandler public void onFrame(PlayerItemFrameChangeEvent e) { guard(e.getPlayer(), e.getItemFrame().getLocation(), e); }

    @EventHandler
    public void onHunger(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && (plugin.game().isPlayer(p) || inside(p.getLocation()))) e.setCancelled(true);
    }

    @EventHandler
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL && e.getEntity() instanceof Player p && inside(p.getLocation()))
            e.setCancelled(true);
    }

    @EventHandler public void onDrop(PlayerDropItemEvent e) { lock(e.getPlayer(), e); }
    @EventHandler public void onSwap(PlayerSwapHandItemsEvent e) { lock(e.getPlayer(), e); }
    @EventHandler public void onClick(InventoryClickEvent e) { if (e.getWhoClicked() instanceof Player p) lock(p, e); }
    @EventHandler public void onDrag(InventoryDragEvent e) { if (e.getWhoClicked() instanceof Player p) lock(p, e); }

    @EventHandler
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p) lock(p, e);
    }
}
