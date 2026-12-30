package my.soroksorok.game;

import io.papermc.paper.scoreboard.numbers.NumberFormat;
import my.soroksorok.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.List;

public final class Sidebar {
    private Sidebar() {}

    /** One board per player; hiders' name tags are hidden on every board. */
    public static void create(Player viewer, List<Player> hiders) {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective o = board.registerNewObjective("sorok", Criteria.DUMMY, Msg.c("&6&lSOROK-SOROK"));
        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        o.numberFormat(NumberFormat.blank());
        Team team = board.registerNewTeam("penyorok");
        team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);
        team.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        hiders.forEach(h -> team.addEntry(h.getName()));
        viewer.setScoreboard(board);
    }

    public static void update(Player p, String... lines) {
        Objective o = p.getScoreboard().getObjective("sorok");
        if (o == null) return;
        for (int i = 0; i < lines.length; i++) {
            Score s = o.getScore("line" + i);
            s.setScore(lines.length - i);
            s.customName(Msg.c(lines[i]));
        }
    }
}
