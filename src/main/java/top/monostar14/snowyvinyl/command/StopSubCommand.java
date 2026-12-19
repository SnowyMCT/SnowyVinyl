package top.monostar14.snowyvinyl.command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.service.PlaybackService;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl stop —— 停止玩家自己的播放，并清掉动作栏提示。
 */
public final class StopSubCommand implements SubCommand {

    @Override
    public String name() {
        return "stop";
    }

    @Override
    public String description() {
        return "停止播放";
    }

    @Override
    public String usage() {
        return "/vinyl stop";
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

        // stop 返回之前正在播放的歌：据此判断应该提示"已停止"还是"本来就没在播"
        SongInfo previous = plugin.getPlayback().stop(player);
        if (previous == null) {
            Messages.send(sender, plugin.getSettings(), "nothing-playing");
            return;
        }
        Messages.send(sender, plugin.getSettings(), "play-stopped", Messages.p("record", previous.name()));
    }
}
