package top.monostar14.snowyvinyl.command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.gui.SongMenu;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl menu —— 打开自动生成的歌曲菜单（分页）。
 *
 * <p>菜单内容完全来自曲库（/vinyl import 导入的歌曲），不再有 gui/vinyl-menu.yml。
 */
public final class MenuSubCommand implements SubCommand {

    @Override
    public String name() {
        return "menu";
    }

    @Override
    public String description() {
        return "打开歌曲菜单";
    }

    @Override
    public String usage() {
        return "/vinyl menu";
    }

    @Override
    public String permission() {
        return "snowyvinyl.use";
    }

    @Override
    public void execute(SnowyVinyl plugin, CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, plugin.getSettings(), "player-only");
            return;
        }
        SongMenu.open(plugin, player, 0);
    }
}
