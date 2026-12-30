package my.soroksorok.command;

import my.soroksorok.Msg;
import my.soroksorok.SorokPlugin;
import my.soroksorok.gui.AdminMenu;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public final class SorokCommand implements TabExecutor {
    private static final List<String> PLAY = List.of("join", "leave");
    private static final List<String> ADMIN = List.of("buildmap", "undomap", "setpos1", "setpos2",
            "setseeker", "sethider", "setlobby", "start", "stop", "menu");
    private final SorokPlugin plugin;

    public SorokCommand(SorokPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase();
        if (!(sender instanceof Player p)) { Msg.send(sender, "&cArahan ini untuk pemain sahaja."); return true; }
        if (!PLAY.contains(sub) && !ADMIN.contains(sub)) {
            Msg.send(p, "&eGuna: /sorok join | leave" + (p.hasPermission("sorok.admin") ? " | " + String.join(" | ", ADMIN) : ""));
            return true;
        }
        if (!p.hasPermission(ADMIN.contains(sub) ? "sorok.admin" : "sorok.play")) {
            Msg.send(p, "&cAnda tiada kebenaran."); return true;
        }
        boolean changesArena = sub.startsWith("set") || sub.equals("buildmap") || sub.equals("undomap");
        if (changesArena && plugin.game().running()) { Msg.send(p, "&cHentikan permainan dahulu."); return true; }
        if (changesArena && plugin.builder().busy()) { Msg.send(p, "&cPembinaan sedang berjalan."); return true; }

        var arena = plugin.arena();
        Location here = p.getLocation();
        switch (sub) {
            case "join" -> {
                if (plugin.builder().busy()) Msg.send(p, "&cArena sedang dibina.");
                else plugin.game().join(p);
            }
            case "leave" -> plugin.game().leave(p);
            case "start" -> plugin.game().start(p);
            case "stop" -> plugin.game().stop(p);
            case "buildmap" -> plugin.builder().build(p);
            case "undomap" -> plugin.builder().undo(p);
            case "setpos1", "setpos2" -> {
                arena.set(sub.substring(3), here.getBlock().getLocation());
                arena.set("cage", null); // manual corners replace the generated cage
                Msg.send(p, "&a" + sub.substring(3) + " disimpan.");
            }
            case "setseeker", "setlobby" -> {
                arena.set(sub.substring(3), here);
                Msg.send(p, "&aLokasi " + sub.substring(3) + " disimpan.");
            }
            case "sethider" -> {
                List<Location> list = new ArrayList<>(arena.hiderSpawns());
                if (args.length > 1 && args[1].equalsIgnoreCase("clear")) list.clear();
                else list.add(here);
                arena.setHiderSpawns(list);
                Msg.send(p, "&aJumlah titik penyorok: " + list.size());
            }
            case "menu" -> AdminMenu.open(p);
            default -> { }
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 2 && args[0].equalsIgnoreCase("sethider")) return List.of("clear");
        if (args.length != 1) return List.of();
        List<String> options = new ArrayList<>(PLAY);
        if (sender.hasPermission("sorok.admin")) options.addAll(ADMIN);
        return options.stream().filter(s -> s.startsWith(args[0].toLowerCase())).toList();
    }
}
