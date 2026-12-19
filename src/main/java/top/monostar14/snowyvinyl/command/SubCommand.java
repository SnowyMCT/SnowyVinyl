package top.monostar14.snowyvinyl.command;

import java.util.List;
import org.bukkit.command.CommandSender;
import top.monostar14.snowyvinyl.SnowyVinyl;

/**
 * 子命令接口：/vinyl 下的每一个动作（play、menu、reload……）都是一个独立类。
 *
 * <p>这样拆的好处：新增一个子命令只要新建一个类、在 CommandModule 里注册一行，
 * 不用去改一个越来越长的 switch；每个子命令的权限、用法、Tab 补全都在自己身上。
 */
public interface SubCommand {

    /** 子命令名，例如 "play"。命令里用小写匹配，但 Tab 补全展示的就是这个字符串。 */
    String name();

    /** 一句话说明，显示在 /vinyl help 里。 */
    String description();

    /** 用法示例，显示在 help 和参数不足的提示里，例如 "/vinyl play cat"。 */
    String usage();

    /** 别名列表（可以为空）。 */
    default List<String> aliases() {
        return List.of();
    }

    /**
     * 需要的权限节点；返回 null 表示不需要权限。
     * 权限节点要同时在 plugin.yml 的 permissions 里声明，否则服务器不知道它的默认值。
     */
    default String permission() {
        return null;
    }

    /** 当前发送者是否可以使用该子命令。分发器在调用 execute 前会先检查。 */
    default boolean canUse(CommandSender sender) {
        return permission() == null || sender.hasPermission(permission());
    }

    /**
     * 执行子命令。
     *
     * @param args 去掉子命令名之后的参数，例如 "/vinyl play cat" 传进来是 ["cat"]
     */
    void execute(SnowyVinyl plugin, CommandSender sender, String[] args);

    /**
     * Tab 补全。参数和 execute 一样是"去掉子命令名之后"的参数。
     *
     * @return 候选列表；没有候选返回空列表（不要返回 null）
     */
    default List<String> tabComplete(SnowyVinyl plugin, CommandSender sender, String[] args) {
        return List.of();
    }
}
