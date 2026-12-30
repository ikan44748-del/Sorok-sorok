package my.soroksorok;

import my.soroksorok.arena.Arena;
import my.soroksorok.build.MapBuilder;
import my.soroksorok.command.SorokCommand;
import my.soroksorok.game.GameManager;
import my.soroksorok.gui.AdminMenu;
import my.soroksorok.listener.GameListener;
import my.soroksorok.listener.ProtectionListener;
import org.bukkit.plugin.java.JavaPlugin;

public final class SorokPlugin extends JavaPlugin {
    private Arena arena;
    private GameManager game;
    private MapBuilder builder;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        arena = new Arena(this);
        game = new GameManager(this);
        builder = new MapBuilder(this);
        SorokCommand command = new SorokCommand(this);
        getCommand("sorok").setExecutor(command);
        getCommand("sorok").setTabCompleter(command);
        var pm = getServer().getPluginManager();
        pm.registerEvents(new GameListener(this), this);
        pm.registerEvents(new ProtectionListener(this), this);
        pm.registerEvents(new AdminMenu(), this);
    }

    @Override
    public void onDisable() {
        if (game != null) game.shutdown();
    }

    public Arena arena() { return arena; }
    public GameManager game() { return game; }
    public MapBuilder builder() { return builder; }
}
