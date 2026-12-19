package top.monostar14.snowyvinyl.config;

import java.io.File;
import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import top.monostar14.snowyvinyl.SnowyVinyl;

/**
 * 语言/文本服务：所有玩家可见文本都放在插件数据目录的 {@code lang/&lt;语言&gt;.yml} 里。
 *
 * <p>用法：
 * <ul>
 *   <li>config.yml 里 {@code language: zh_cn} 选择语言；</li>
 *   <li>插件启动时把 jar 里自带的 {@code lang/zh_cn.yml}、{@code lang/en_us.yml} 释放到数据目录
 *       （已存在的不覆盖，服主可以自己改文案）；</li>
 *   <li>其它代码用 {@link #get(String)} / {@link #getList(String)} 取文本，
 *       缺失的键会回退到 zh_cn，再缺失才显示 {@code [缺少语言键: xxx]}；</li>
 *   <li>GUI 配置文件（gui/*.yml）里的文本字段可以写 {@code "@gui.personal-settings.title"} 这种形式，
 *       以 {@code @} 开头表示"这是语言文件的键"，由 {@link #resolve(String)} 翻译成当前语言的实际文本。
 *       不写 {@code @} 就按原样当普通 MiniMessage 文本用（方便在 gui 配置里直接写一次性文本）。</li>
 *   <li>/vinyl reload 会调用 {@link #reload()}，改完语言文件不用重启。</li>
 * </ul>
 */
public final class LanguageService {

    /** 支持的语言代码（也是 lang/ 下的文件名）。第一个是默认/兜底语言。 */
    public static final List<String> SUPPORTED = List.of("zh_cn", "en_us");

    private final SnowyVinyl plugin;

    /** 当前语言的配置。 */
    private FileConfiguration current;

    /** 兜底语言（zh_cn）的配置：当前语言缺键时从这里取。 */
    private FileConfiguration fallback;

    private String language = "zh_cn";

    public LanguageService(SnowyVinyl plugin) {
        this.plugin = plugin;
    }



    /**
     * 重新读取语言文件。会在数据目录 lang/ 下补齐缺少的默认语言文件。
     */
    public void reload() {
        String code = plugin.getSettings().language().toLowerCase(Locale.ROOT);
        if (!SUPPORTED.contains(code)) {
            plugin.getLogger().warning("config.yml 里的 language: " + code + " 不受支持（可选："
                    + String.join(", ", SUPPORTED) + "），已回退到 zh_cn。");
            code = "zh_cn";
        }
        this.language = code;

        File dir = new File(plugin.getDataFolder(), "lang");
        if (!dir.exists() && !dir.mkdirs()) {
            plugin.getLogger().warning("无法创建语言目录: " + dir);
        }
        // 把 jar 里自带的语言文件释放出来（已存在的不覆盖，保留服主修改）
        for (String c : SUPPORTED) {
            File f = new File(dir, c + ".yml");
            if (!f.exists()) {
                plugin.saveResource("lang/" + c + ".yml", false);
            }
        }

        current = YamlConfiguration.loadConfiguration(new File(dir, code + ".yml"));
        fallback = YamlConfiguration.loadConfiguration(new File(dir, "zh_cn.yml"));
        plugin.getLogger().info("已加载语言 " + code + "（lang/" + code + ".yml）。");
    }

    /** 当前语言代码，例如 "zh_cn"。 */
    public String language() {
        return language;
    }

    /** 取一条文本（未解析 MiniMessage）。当前语言缺失时回退到 zh_cn；再缺返回显眼的占位提示。 */
    public String get(String path) {
        String value = current == null ? null : current.getString(path);
        if (value == null && fallback != null) {
            value = fallback.getString(path);
        }
        return value == null ? "<red>[缺少语言键: " + path + "]</red>" : value;
    }

    /** 取一条文本，缺失时用调用方给的默认值。 */
    public String get(String path, String defaultValue) {
        String value = current == null ? null : current.getString(path);
        if (value == null && fallback != null) {
            value = fallback.getString(path);
        }
        return value == null ? defaultValue : value;
    }

    /** 取一组文本行（lore 之类）。当前语言没有则回退到 zh_cn；都没有返回空列表。 */
    public List<String> getList(String path) {
        List<String> value = current == null ? null : current.getStringList(path);
        if ((value == null || value.isEmpty()) && fallback != null) {
            value = fallback.getStringList(path);
        }
        return value == null ? List.of() : value;
    }

    /**
     * 把 GUI 配置里的文本字段翻译成实际文本：
     * 以 {@code @} 开头表示后面是语言键（例如 "@messages.prefix"），否则原样返回。
     */
    public String resolve(String raw) {
        if (raw == null) {
            return null;
        }
        if (raw.startsWith("@")) {
            return get(raw.substring(1));
        }
        return raw;
    }
}
