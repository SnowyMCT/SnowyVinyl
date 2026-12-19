package top.monostar14.snowyvinyl.command;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.JukeboxSong;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.util.DiscItem;
import top.monostar14.snowyvinyl.service.JukeboxPackService;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.service.SongLibrary;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl disc &lt;歌曲id&gt; —— 把一首歌做成唱片物品。
 *
 * <p>拿到唱片后右键原版唱片机（Jukebox）即可放入播放：播放的是资源包里的原曲，
 * 由原版机制自动暂停背景音乐、处理弹出/破坏唱片机/比较器信号。
 * 歌曲必须已经通过 jukebox_song 数据包注册（导入时自动写入并 reloadData）。
 */
public final class DiscSubCommand implements SubCommand {

    @Override
    public String name() {
        return "disc";
    }

    @Override
    public String description() {
        return "把一首歌做成唱片（放进唱片机播放）";
    }

    @Override
    public String usage() {
        return "/vinyl disc <歌曲id>";
    }

    @Override
    public List<String> aliases() {
        return List.of("record");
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

        JukeboxPackService jukebox = plugin.getJukebox();
        JukeboxSong jukeboxSong = jukebox.songFor(song);
        if (jukeboxSong == null) {
            Messages.sendRaw(sender, plugin.getLanguage().get("messages.disc.not-registered"));
            Messages.sendRaw(sender, plugin.getLanguage().get("messages.disc.not-registered-hint"));
            return;
        }

        ItemStack disc = DiscItem.create(plugin, song, jukeboxSong);
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(disc);
        // 背包满了就掉在脚下，别把唱片吞了
        leftover.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));

        Messages.sendRaw(sender, plugin.getLanguage().get("messages.disc.received"), Messages.p("record", song.name()));
        Messages.sendRaw(sender, plugin.getLanguage().get("messages.disc.hint"));
    }

    @Override
    public List<String> tabComplete(SnowyVinyl plugin, CommandSender sender, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            SongLibrary library = plugin.getSongLibrary();
            return library.ids().stream()
                    .filter(id -> id.startsWith(prefix))
                    .sorted()
                    .toList();
        }
        return List.of();
    }
}
