package top.monostar14.snowyvinyl.command;

import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.command.SubCommand;
import top.monostar14.snowyvinyl.gui.GuiManager;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl settings —— 打开个人设置页面。
 *
 * <p>页面内容来自 gui/personal-settings.yml。

 */
public final class SettingsSubCommand implements SubCommand {

    @Override
    public String name() {
        return "settings";
    }

    @Override
    public String description() {
        return "打开个人设置页面";
    }

    @Override
    public String usage() {
        return "/vinyl settings";
    }

    @Override
    public List<String> aliases() {
        return List.of("prefs");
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
        // 每个玩家打开自己的设置页面（偏好按 UUID 存）
        plugin.getGui().open("personal-settings", player);
    }
}
