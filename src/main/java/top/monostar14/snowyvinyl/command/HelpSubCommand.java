package top.monostar14.snowyvinyl.command;

import java.util.List;
import org.bukkit.command.CommandSender;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.command.VinylCommand;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl help —— 列出当前发送者有权使用的子命令。
 *
 * <p>它需要访问命令分发器里的子命令列表，所以在构造时把 {@link VinylCommand} 传进来。
 */
public final class HelpSubCommand implements SubCommand {

    private final VinylCommand parent;

    public HelpSubCommand(VinylCommand parent) {
        this.parent = parent;
    }

    @Override
    public String name() {
        return "help";
    }

    @Override
    public String description() {
        return "显示命令帮助";
    }

    @Override
    public String usage() {
        return "/vinyl help";
    }

    @Override
    public List<String> aliases() {
        return List.of("?");
    }

    @Override
    public void execute(SnowyVinyl plugin, CommandSender sender, String[] args) {
        // 标题/行格式/每个子命令的说明都来自语言文件
        sender.sendMessage(Messages.parse(plugin.getSettings().message("help-header")));
        String lineTemplate = plugin.getLanguage().get("messages.help-line");

        for (SubCommand sub : parent.subCommands()) {
            // 没权限用的子命令不展示，避免暴露管理命令
            if (!sub.canUse(sender)) {
                continue;
            }
            String desc = plugin.getLanguage().get("commands." + sub.name(), sub.description());
            sender.sendMessage(Messages.parse(lineTemplate
                    .replace("<usage>", sub.usage())
                    .replace("<desc>", desc)));
        }
    }
}
