package my.soroksorok.game;

import my.soroksorok.SorokPlugin;
import my.soroksorok.arena.Arena;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Saves a player's belongings to disk so that a crash cannot lose them. */
public final class PlayerStore {
    private final SorokPlugin plugin;
    private final File file;
    private final YamlConfiguration yml;

    public PlayerStore(SorokPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
        this.yml = YamlConfiguration.loadConfiguration(file);
    }

    public void save(Player p) {
        String k = p.getUniqueId().toString();
        yml.set(k + ".items", Arrays.asList(p.getInventory().getContents()));
        yml.set(k + ".location", Arena.encode(p.getLocation()));
        yml.set(k + ".mode", p.getGameMode().name());
        yml.set(k + ".food", p.getFoodLevel());
        yml.set(k + ".health", p.getHealth());
        yml.set(k + ".effects", new ArrayList<>(p.getActivePotionEffects()));
        write();
        p.getInventory().clear();
        clearEffects(p);
        p.setGameMode(GameMode.ADVENTURE);
        p.setFoodLevel(20);
    }

    public void restore(Player p) {
        String k = p.getUniqueId().toString();
        if (!yml.contains(k)) return;
        setScale(p, 1.0);
        clearEffects(p);
        if (p.getGameMode() == GameMode.SPECTATOR) p.setSpectatorTarget(null);
        p.getInventory().clear();
        List<?> items = yml.getList(k + ".items", List.of());
        p.getInventory().setContents(items.stream().map(o -> (ItemStack) o).toArray(ItemStack[]::new));
        var back = Arena.decode(yml.getString(k + ".location"));
        if (back != null) p.teleport(back);
        p.setGameMode(GameMode.valueOf(yml.getString(k + ".mode", "SURVIVAL")));
        p.setFoodLevel(yml.getInt(k + ".food", 20));
        var max = attribute(p, "max_health", "generic.max_health");
        p.setHealth(Math.max(1, Math.min(yml.getDouble(k + ".health", 20), max == null ? 20 : max.getValue())));
        for (Object o : yml.getList(k + ".effects", List.of())) p.addPotionEffect((PotionEffect) o);
        p.setScoreboard(plugin.getServer().getScoreboardManager().getMainScoreboard());
        yml.set(k, null);
        write();
    }

    public static void clearEffects(Player p) {
        for (PotionEffect e : p.getActivePotionEffects()) p.removePotionEffect(e.getType());
    }

    /** Attribute names changed between versions, so look them up by key. */
    private static AttributeInstance attribute(Player p, String modern, String legacy) {
        Attribute a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(modern));
        if (a == null) a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(legacy));
        return a == null ? null : p.getAttribute(a);
    }

    public static void setScale(Player p, double value) {
        AttributeInstance i = attribute(p, "scale", "generic.scale");
        if (i != null) i.setBaseValue(value);
    }

    private void write() {
        try { yml.save(file); }
        catch (IOException e) { plugin.getLogger().severe("Gagal simpan players.yml: " + e.getMessage()); }
    }
}
