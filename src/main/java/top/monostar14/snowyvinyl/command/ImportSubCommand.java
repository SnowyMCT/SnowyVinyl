package top.monostar14.snowyvinyl.command;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.service.JukeboxPackService;
import top.monostar14.snowyvinyl.service.ResourcePackService;
import top.monostar14.snowyvinyl.service.SongLibrary;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl import —— 扫描 musics 文件夹，把 .ogg 歌曲导入曲库。
 *
 * <p>做三件事：
 * <ol>
 *   <li>扫描 plugins/SnowyVinyl/musics/，解析时长，写入 songs.yml；</li>
 *   <li>重建资源包（把 .ogg 打进资源包并更新 HTTP 服务提供的内容）；</li>
 *   <li>生成/更新唱片机歌曲数据包并热重载（jukebox_song 注册表），
 *       这样 /vinyl disc 做出来的唱片能直接塞进唱片机；</li>
 *   <li>如果是玩家执行的，顺手给他发一次新的资源包，不用重进服务器。</li>
 * </ol>
 */
public final class ImportSubCommand implements SubCommand {

    @Override
    public String name() {
        return "import";
    }

    @Override
    public String description() {
        return "导入 musics 文件夹里的歌曲";
    }

    @Override
    public String usage() {
        return "/vinyl import";
    }

    @Override
    public String permission() {
        return "snowyvinyl.admin";
    }

    @Override
    public void execute(SnowyVinyl plugin, CommandSender sender, String[] args) {
        SongLibrary library = plugin.getSongLibrary();
        SongLibrary.ImportResult result = library.importAll();

        // 重建资源包
        ResourcePackService pack = plugin.getResourcePack();
        pack.rebuild();

        // 生成/更新唱片机歌曲数据文件
        JukeboxPackService jukebox = plugin.getJukebox();
        jukebox.sync();

        var lang = plugin.getLanguage();
        String skippedText = result.skipped() > 0
                ? lang.get("messages.import.skipped").replace("<count>", String.valueOf(result.skipped()))
                : "";
        Messages.sendRaw(sender, lang.get("messages.import.done")
                .replace("<skipped>", skippedText), Messages.p("total", result.total()),
                Messages.p("added", result.added()), Messages.p("updated", result.updated()));
        Messages.sendRaw(sender, lang.get("messages.import.library"),
                Messages.p("records", library.ids().isEmpty()
                        ? lang.get("messages.import.library-empty") : String.join(", ", library.ids())));
        if (pack.oggCount() > 0) {
            Messages.sendRaw(sender, lang.get("messages.import.pack-updated"), Messages.p("url", pack.packUrl()));
        }

        // 原版 jukebox_song 注册表只在启动时加载：新歌的唱片需要重启一次服务器才生效
        java.util.List<String> pending = jukebox.pendingIds();
        if (!pending.isEmpty()) {
            Messages.sendRaw(sender, lang.get("messages.import.pending"),
                    Messages.p("ids", String.join(", ", pending)));
            Messages.sendRaw(sender, lang.get("messages.import.pending-hint"));
        }

        // 玩家执行的：立刻发一次新资源包，省得重进服务器
        if (sender instanceof Player player) {
            pack.sendPack(player);
        }
    }
}
