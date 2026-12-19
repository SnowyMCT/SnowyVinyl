package top.monostar14.snowyvinyl.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.config.Settings;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * /vinyl 命令的"分发器"：只管把参数路由到对应的 {@link SubCommand}。
 *
 * <p>实现的是 {@link TabExecutor}，它同时包含两个能力：
 * {@code onCommand}（执行）和 {@code onTabComplete}（Tab 补全）。
 * 在 CommandModule 里分别通过 {@code setExecutor} 和 {@code setTabCompleter} 绑定。
 *
 * <p>约定：{@code onCommand} 返回 true 表示"命令已正确处理"，
 * 返回 false 时 Bukkit 会把 plugin.yml 里的 usage 发给玩家。这里所有情况都自己处理，统一返回 true。
 */
public final class VinylCommand implements TabExecutor {

    private final SnowyVinyl plugin;

    /** 保持注册顺序，help 列表按这个顺序展示。 */
    private final List<SubCommand> subCommands = new ArrayList<>();

    /** 名字（含别名）-> 子命令，查找用，全部小写。 */
    private final Map<String, SubCommand> lookup = new HashMap<>();

    public VinylCommand(SnowyVinyl plugin) {
        this.plugin = plugin;
    }

    /** 注册子命令（由 CommandModule 调用）。名字和别名在此时统一转小写。 */
    public void register(SubCommand... subs) {
        for (SubCommand sub : subs) {
            subCommands.add(sub);
            lookup.put(sub.name().toLowerCase(Locale.ROOT), sub);
            for (String alias : sub.aliases()) {
                lookup.put(alias.toLowerCase(Locale.ROOT), sub);
            }
        }
    }

    /** 供 help 子命令读取全部子命令（返回副本，防止外部误改）。 */
    public List<SubCommand> subCommands() {
        return List.copyOf(subCommands);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        Settings settings = plugin.getSettings();

        // 不带任何参数时，默认显示帮助
        if (args.length == 0) {
            SubCommand help = lookup.get("help");
            if (help != null) {
                help.execute(plugin, sender, new String[0]);
            }
            return true;
        }

        SubCommand sub = lookup.get(args[0].toLowerCase(Locale.ROOT));
        if (sub == null) {
            Messages.send(sender, settings, "unknown-subcommand", Messages.p("input", args[0]));
            return true;
        }

        // 权限在分发器统一检查，子命令自己不需要再判断
        if (!sub.canUse(sender)) {
            Messages.send(sender, settings, "no-permission");
            return true;
        }

        // 去掉第一个参数（子命令名），剩下的交给子命令
        String[] rest = Arrays.copyOfRange(args, 1, args.length);
        sub.execute(plugin, sender, rest);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            // 正在输入子命令名：给出所有"自己有权限用的"子命令，并按已输入前缀过滤
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return subCommands.stream()
                    .filter(sub -> sub.canUse(sender))
                    .map(SubCommand::name)
                    .filter(name -> name.startsWith(prefix))
                    .sorted()
                    .toList();
        }

        // 已经有子命令名了：把剩余参数交给它去补全
        SubCommand sub = lookup.get(args[0].toLowerCase(Locale.ROOT));
        if (sub == null || !sub.canUse(sender)) {
            return List.of();
        }
        return sub.tabComplete(plugin, sender, Arrays.copyOfRange(args, 1, args.length));
    }
}
