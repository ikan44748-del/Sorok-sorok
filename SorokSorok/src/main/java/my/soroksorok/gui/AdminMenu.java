package my.soroksorok.gui;

import my.soroksorok.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public final class AdminMenu implements Listener {
    private record Button(int slot, Material icon, String name, String command) {}

    private static final List<Button> BUTTONS = List.of(
            new Button(1, Material.BRICKS, "&6Bina Peta", "buildmap"),
            new Button(3, Material.TNT, "&cBuang Peta", "undomap"),
            new Button(5, Material.LIME_DYE, "&aMula Permainan", "start"),
            new Button(7, Material.RED_DYE, "&cHenti Permainan", "stop"),
            new Button(10, Material.WOODEN_AXE, "&eTetapkan Pos 1", "setpos1"),
            new Button(12, Material.STONE_AXE, "&eTetapkan Pos 2", "setpos2"),
            new Button(14, Material.IRON_BARS, "&eTitik Pencari", "setseeker"),
            new Button(16, Material.LEATHER_BOOTS, "&eTambah Titik Penyorok", "sethider"),
            new Button(22, Material.BEACON, "&bTetapkan Lobi", "setlobby"));

    private static final class Holder implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    public static void open(Player p) {
        Holder holder = new Holder();
        holder.inventory = Bukkit.createInventory(holder, 27, Msg.c("&8Menu Sorok-Sorok"));
        for (Button b : BUTTONS) {
            ItemStack item = new ItemStack(b.icon);
            item.editMeta(m -> m.displayName(Msg.c(b.name)));
            holder.inventory.setItem(b.slot, item);
        }
        p.openInventory(holder.inventory);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p) || e.getClickedInventory() != e.getView().getTopInventory()) return;
        for (Button b : BUTTONS)
            if (b.slot == e.getSlot()) {
                p.closeInventory();
                p.performCommand("sorok " + b.command);
                return;
            }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }
}
