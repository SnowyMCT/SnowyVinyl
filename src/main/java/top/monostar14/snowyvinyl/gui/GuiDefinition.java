package top.monostar14.snowyvinyl.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import top.monostar14.snowyvinyl.config.LanguageService;

/**
 * 一个"完全由配置文件描述"的 GUI（gui/&lt;菜单id&gt;.yml 的内存模型）。
 *
 * <p>配置文件结构（以 personal-settings.yml 为例）：
 * <pre>
 * title: "&lt;gradient&gt;个人设置&lt;/gradient&gt;"
 * layout:
 *   - "#########"
 *   - "# S   I #"
 *   - "#########"
 * states:
 *   stop-background-music:
 *     on: "&lt;green&gt;开启&lt;/green&gt;"
 *     off: "&lt;red&gt;关闭&lt;/red&gt;"
 * items:
 *   "#":
 *     material: GRAY_STAINED_GLASS_PANE
 *     name: " "
 *   S:
 *     material: JUKEBOX
 *     material-off: NOTE_BLOCK
 *     name: "..."
 *     lore: ["..."]
 *     actions: ["toggle:stop-background-music"]
 * </pre>
 *
 * <p>规则：
 * <ul>
 *   <li>layout 每行必须正好 9 个字符，行数 1~6；每个字符对应 items 里的一个键，空格表示这一格留空；</li>
 *   <li>layout 里出现的字符必须在 items 里有定义，否则加载时直接报错（配置写错能在控制台看到原因）；</li>
 *   <li>title / name / lore 里的 <b>&lt;player&gt;</b> 会被替换成玩家名，
 *       开关物品里的 <b>&lt;state&gt;</b> 会按 states 里的 on/off 替换。</li>
 * </ul>
 */
public final class GuiDefinition {

    /** 开关的开/关文字。 */
    public record StateTexts(String on, String off) {
    }

    private final String id;
    private final String title;
    private final List<String> layout;
    private final Map<Character, GuiItemDefinition> items;
    private final Map<String, StateTexts> states;

    private GuiDefinition(String id, String title, List<String> layout,
                          Map<Character, GuiItemDefinition> items, Map<String, StateTexts> states) {
        this.id = id;
        this.title = title;
        this.layout = layout;
        this.items = items;
        this.states = states;
    }

    /**
     * 用代码直接构造一个菜单定义（不走 yml）。
     * 给"根据数据动态生成"的菜单用，例如歌曲菜单（每首歌一个物品、带分页）。
     */
    public static GuiDefinition of(String id, String title, List<String> layout,
                                   Map<Character, GuiItemDefinition> items) {
        return new GuiDefinition(id, title, List.copyOf(layout), Map.copyOf(items), Map.of());
    }

    /**
     * 解析一个 GUI 配置。出错时抛 {@link IllegalArgumentException}，由调用方记录日志并跳过该菜单。
     */
    public static GuiDefinition parse(String id, ConfigurationSection cfg, LanguageService lang) {
        String title = lang.resolve(cfg.getString("title", "<white>" + id + "</white>"));

        List<String> layout = new ArrayList<>(cfg.getStringList("layout"));
        if (layout.isEmpty()) {
            throw new IllegalArgumentException("缺少 layout（每行 9 个字符的字符串列表）");
        }
        if (layout.size() > 6) {
            throw new IllegalArgumentException("layout 最多 6 行，当前 " + layout.size() + " 行");
        }
        for (int row = 0; row < layout.size(); row++) {
            if (layout.get(row).length() != 9) {
                throw new IllegalArgumentException("layout 第 " + (row + 1) + " 行必须正好 9 个字符，当前是 "
                        + layout.get(row).length() + " 个: \"" + layout.get(row) + "\"");
            }
        }

        // 解析 states（可选）
        Map<String, StateTexts> states = new HashMap<>();
        ConfigurationSection statesSection = cfg.getConfigurationSection("states");
        if (statesSection != null) {
            for (String key : statesSection.getKeys(false)) {
                // 注意：YAML 1.1 会把没加引号的 on/off 解析成布尔键 true/false，
                // 所以 gui 配置里必须写成 "on": / "off":（jar 自带的默认配置已经加引号）
                states.put(key, new StateTexts(
                        lang.resolve(statesSection.getString(key + ".on", "<green>开启</green>")),
                        lang.resolve(statesSection.getString(key + ".off", "<red>关闭</red>"))));
            }
        }

        // 解析 items
        ConfigurationSection itemsSection = cfg.getConfigurationSection("items");
        if (itemsSection == null) {
            throw new IllegalArgumentException("缺少 items 段");
        }
        Map<Character, GuiItemDefinition> items = new HashMap<>();
        for (String key : itemsSection.getKeys(false)) {
            if (key.length() != 1) {
                throw new IllegalArgumentException("items 的键必须是单个字符（布局里一格），但发现 \"" + key + "\"");
            }
            ConfigurationSection itemCfg = itemsSection.getConfigurationSection(key);
            if (itemCfg == null) {
                continue;
            }
            Material material = parseMaterial(itemCfg.getString("material"), "items." + key + ".material");
            Material materialOff = itemCfg.contains("material-off")
                    ? parseMaterial(itemCfg.getString("material-off"), "items." + key + ".material-off")
                    : null;
            Boolean glowOff = itemCfg.contains("glow-off") ? itemCfg.getBoolean("glow-off") : null;
            // name：字符串，@ 开头查语言文件
            String name = lang.resolve(itemCfg.getString("name", " "));
            // lore：两种写法都支持——
            //   1) 字符串 "@键"：整段列表去语言文件取；
            //   2) 普通字符串列表：每行独立 resolve（老配置的字面文本照常工作）
            List<String> lore = new ArrayList<>();
            if (itemCfg.isString("lore")) {
                String raw = itemCfg.getString("lore");
                if (raw != null && raw.startsWith("@")) {
                    lore.addAll(lang.getList(raw.substring(1)));
                } else if (raw != null) {
                    lore.add(lang.resolve(raw));
                }
            } else {
                for (String line : itemCfg.getStringList("lore")) {
                    lore.add(lang.resolve(line));
                }
            }
            List<String> actions = new ArrayList<>(itemCfg.getStringList("actions"));
            items.put(key.charAt(0), new GuiItemDefinition(
                    material,
                    materialOff,
                    name,
                    lore,
                    itemCfg.getBoolean("glow", false),
                    glowOff,
                    actions));
        }

        // 校验 layout 里用到的字符都有物品定义
        for (int row = 0; row < layout.size(); row++) {
            String line = layout.get(row);
            for (int col = 0; col < 9; col++) {
                char ch = line.charAt(col);
                if (ch != ' ' && !items.containsKey(ch)) {
                    throw new IllegalArgumentException("layout 第 " + (row + 1) + " 行第 " + (col + 1)
                            + " 列使用了字符 '" + ch + "'，但 items 里没有定义它");
                }
            }
        }

        return new GuiDefinition(id, title, layout, items, states);
    }

    private static Material parseMaterial(String name, String path) {
        if (name == null) {
            throw new IllegalArgumentException("缺少 " + path);
        }
        Material material = Material.matchMaterial(name);
        if (material == null) {
            throw new IllegalArgumentException(path + " 不是有效的材质名: " + name);
        }
        return material;
    }

    public String id() {
        return id;
    }

    public String title() {
        return title;
    }

    public List<String> layout() {
        return layout;
    }

    /** 行数（由 layout 的行数决定）。 */
    public int rows() {
        return layout.size();
    }

    public Map<Character, GuiItemDefinition> items() {
        return items;
    }

    public Map<String, StateTexts> states() {
        return states;
    }
}
