package my.soroksorok.game;

import my.soroksorok.Msg;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public enum Items {
    STICK(Material.STICK, "&c&lKayu Pencari", 1),
    RADAR(Material.COMPASS, "&b&lRadar Pencari", 1),
    SMOKE(Material.SNOWBALL, "&7&lBom Asap", 3),
    GHOST(Material.FEATHER, "&f&lLangkah Halimunan", 1),
    DECOY(Material.NOTE_BLOCK, "&d&lBunyi Palsu", 1);

    private static final NamespacedKey KEY = new NamespacedKey("soroksorok", "item");
    private final Material material;
    private final String name;
    private final int amount;

    Items(Material material, String name, int amount) {
        this.material = material;
        this.name = name;
        this.amount = amount;
    }

    public ItemStack create() {
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Msg.c(name));
        meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, name());
        item.setItemMeta(meta);
        return item;
    }

    public boolean is(ItemStack item) {
        return item != null && item.hasItemMeta()
                && name().equals(item.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING));
    }
}
