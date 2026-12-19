package top.monostar14.snowyvinyl.command;

import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.service.PlaybackService;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.service.SongLibrary;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl status —— 显示插件状态：版本、已加载模块、曲库大小、当前播放的歌。
 */
public final class StatusSubCommand implements SubCommand {

    @Override
    public String name() {
        return "status";
    }

    @Override
    public String description() {
        return "查看插件与播放状态";
    }

    @Override
    public String usage() {
        return "/vinyl status";
    }

    @Override
    public String permission() {
        return "snowyvinyl.use";
    }

    @Override
    public void execute(SnowyVinyl plugin, CommandSender sender, String[] args) {
        String version = plugin.getPluginMeta().getVersion();
        int songCount = plugin.getSongLibrary().size();

        var lang = plugin.getLanguage();
        sender.sendMessage(Messages.parse(lang.get("messages.status.header"), Messages.p("version", version)));
        sender.sendMessage(Messages.parse(lang.get("messages.status.songs"), Messages.p("count", songCount)));

        if (sender instanceof Player player) {
            SongInfo current = plugin.getPlayback().current(player);
            if (current == null) {
                sender.sendMessage(Messages.parse(lang.get("messages.status.current-none")));
            } else {
                sender.sendMessage(Messages.parse(lang.get("messages.status.current"),
                        Messages.p("record", current.name()),
                        Messages.p("artist", current.author().isBlank()
                                ? lang.get("messages.unknown-artist") : current.author()),
                        Messages.p("source", current.type().label())));
            }
        }
    }

    @Override
    public List<String> tabComplete(SnowyVinyl plugin, CommandSender sender, String[] args) {
        return List.of();
    }
}
