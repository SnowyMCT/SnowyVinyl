package top.monostar14.snowyvinyl.command;

import org.bukkit.command.CommandSender;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.gui.GuiManager;
import top.monostar14.snowyvinyl.service.ResourcePackService;
import top.monostar14.snowyvinyl.service.PlaybackService;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl reload —— 重载配置（需要管理权限）。
 *
 * <p>一次完整的"热重载"要做两件事：
 * <ol>
 *   <li>重新读取 config.yml（{@code plugin.getSettings().reload()}）；</li>
 *   <li>把"读取时就固定下来的东西"按新配置重建——
 *       这里是播放服务的定时任务（刷新间隔、开关可能变了）。</li>
 * </ol>
 *
 * <p>无法热重载的东西：plugin.yml 里的命令、权限、描述，以及监听器注册。
 * 这些改动需要重启服务器（或至少重新加载插件）。
 */
public final class ReloadSubCommand implements SubCommand {

    @Override
    public String name() {
        return "reload";
    }

    @Override
    public String description() {
        return "重载配置文件";
    }

    @Override
    public String usage() {
        return "/vinyl reload";
    }

    @Override
    public String permission() {
        return "snowyvinyl.admin";
    }

    @Override
    public void execute(SnowyVinyl plugin, CommandSender sender, String[] args) {
        plugin.getSettings().reload();
        // 语言/文案可能改了（config.yml 的 language 或 lang/*.yml），先重载语言再重载 GUI
        plugin.getLanguage().reload();
        // 定时任务的周期/开关可能在配置里改了，按新配置重新排一次
        plugin.getPlayback().restartTask();
        // gui/*.yml 也可能改了，重新加载所有菜单配置
        plugin.getGui().reload();
        // 资源包相关配置可能变了，重建一次并同步哈希
        plugin.getResourcePack().rebuild();

        Messages.send(sender, plugin.getSettings(), "reloaded");
        // 给控制台留个记录，方便排查"到底是谁什么时候重载的"
        plugin.getLogger().info(sender.getName() + " 重载了配置。");
    }
}
