package top.monostar14.snowyvinyl.gui;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * GUI 管理器：把 gui/*.yml 加载成 {@link GuiDefinition}，并按 id 打开菜单。
 *
 * <p>配置位置：插件数据目录下的 {@code gui/} 文件夹（首次启动会从 jar 里复制默认配置）。
 * 想加一个新菜单：在 gui/ 里放一个 xxx.yml，然后用动作 {@code open:xxx} 或代码里
 * {@code guiManager.open("xxx", player)} 打开即可，不需要写 Java 类。
 *
 * <p>/vinyl reload 会调用 {@link #reload()}，所以改完 gui/*.yml 不需要重启服务器。
 */
public final class GuiManager {

    /** jar 里自带的默认 GUI 配置，首次启动时释放到数据目录。 */
    private static final List<String> DEFAULT_GUIS = List.of("personal-settings");

    private final SnowyVinyl plugin;

    /** 菜单 id（文件名去掉 .yml） -> 解析结果。 */
    private final Map<String, GuiDefinition> definitions = new HashMap<>();

    public GuiManager(SnowyVinyl plugin) {
        this.plugin = plugin;
    }


    /** 启动：释放默认 gui 配置并加载所有菜单。 */
    public void init() {
        ensureDefaultFiles();
        reload();
    }

    /** 停服/卸载：清空缓存。 */
    public void shutdown() {
        definitions.clear();
    }

    private File guiDir() {
        return new File(plugin.getDataFolder(), "gui");
    }

    /** 把 jar 里的默认 gui/*.yml 释放到数据目录；已经存在的文件不覆盖（保留服务器主人的修改）。 */
    private void ensureDefaultFiles() {
        File dir = guiDir();
        if (!dir.exists() && !dir.mkdirs()) {
            plugin.getLogger().warning("无法创建 GUI 配置目录: " + dir);
            return;
        }
        for (String id : DEFAULT_GUIS) {
            File file = new File(dir, id + ".yml");
            if (!file.exists()) {
                // saveResource 会从 jar 的 resources 里复制 gui/<id>.yml
                plugin.saveResource("gui/" + id + ".yml", false);
            }
        }
    }

    /**
     * 重新读取 gui/ 下的所有 .yml。
     * 单个菜单配置写错只跳过它并打警告，不影响其它菜单和插件启动。
     */
    public void reload() {
        definitions.clear();
        File dir = guiDir();
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.ROOT).endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            String id = file.getName().substring(0, file.getName().length() - ".yml".length());
            try {
                YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
                definitions.put(id, GuiDefinition.parse(id, cfg, plugin.getLanguage()));
            } catch (Exception e) {
                plugin.getLogger().warning("GUI 配置 " + file.getName() + " 加载失败: " + e.getMessage());
            }
        }
        plugin.getLogger().info("已加载 " + definitions.size() + " 个 GUI 菜单配置。");
    }

    /** 按 id 打开菜单。找不到配置时给玩家提示并在控制台警告。 */
    public boolean open(String id, Player player) {
        GuiDefinition definition = definitions.get(id);
        if (definition == null) {
            plugin.getLogger().warning("找不到 GUI 配置: gui/" + id + ".yml");
            Messages.sendRaw(player, plugin.getLanguage().get("messages.gui-missing")
                    .replace("<id>", id));
            return false;
        }
        new ConfigurableMenu(plugin, definition, player).open(player);
        return true;
    }
}
