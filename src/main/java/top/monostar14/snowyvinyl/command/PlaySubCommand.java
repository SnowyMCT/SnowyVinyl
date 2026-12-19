package top.monostar14.snowyvinyl.command;

import java.util.List;
import java.util.Locale;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.service.PlaybackService;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.service.SongLibrary;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl play &lt;歌曲id&gt; —— 让玩家自己播放一首已导入的歌（.ogg 资源包或 .nbs 音符盒都支持）。
 */
public final class PlaySubCommand implements SubCommand {

    @Override
    public String name() {
        return "play";
    }

    @Override
    public String description() {
        return "播放一首歌";
    }

    @Override
    public String usage() {
        return "/vinyl play <歌曲id>";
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
        if (args.length == 0) {
            Messages.sendRaw(sender, plugin.getLanguage().get("messages.usage"), Messages.p("usage", usage()));
            return;
        }

        SongLibrary library = plugin.getSongLibrary();
        SongInfo song = library.get(args[0]);
        if (song == null) {
            Messages.send(sender, plugin.getSettings(), "unknown-disc",
                    Messages.p("input", args[0]),
                    Messages.p("records", library.ids().isEmpty() ? plugin.getLanguage().get("messages.empty-library") : String.join(", ", library.ids())));
            return;
        }

        boolean started = plugin.getPlayback().play(player, song);
        if (!started) {
            Messages.sendRaw(sender, plugin.getLanguage().get("messages.play-failed"), Messages.p("id", song.id()));
            return;
        }
        Messages.send(sender, plugin.getSettings(), "play-started", Messages.p("record", song.name()));
    }

    @Override
    public List<String> tabComplete(SnowyVinyl plugin, CommandSender sender, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return plugin.getSongLibrary().ids().stream()
                    .filter(id -> id.startsWith(prefix))
                    .sorted()
                    .toList();
        }
        return List.of();
    }
}
