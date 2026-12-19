package top.monostar14.snowyvinyl.config;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import top.monostar14.snowyvinyl.SnowyVinyl;

/**
 * 配置读取类：把 config.yml 里的键解析成强类型字段。
 *
 * <p>约定：<b>整个插件只有这一个类直接读取 config.yml</b>。
 * 其它代码想拿配置就调用这里的方法，好处是：
 * <ul>
 *   <li>键名只出现一次，改名不会漏改；</li>
 *   <li>类型转换、默认值、范围限制集中在一处；</li>
 *   <li>热重载只需要调用一次 {@link #reload()}。</li>
 * </ul>
 *
 * <p>注意：字段缓存的是"标量配置"（开关、数字、字符串）。
 * 如果是 {@code messages} 这种一整段键值表，就别缓存 {@link FileConfiguration} 对象——
 * reloadConfig() 之后旧对象会失效，所以 {@link #message(String)} 每次都从
 * {@code plugin.getConfig()} 现取。
 */
public final class Settings {

    private final SnowyVinyl plugin;

    // ---- 标量配置字段（在 reload() 里统一刷新） ----
    private boolean debug;
    private String language;
    private boolean welcomeEnabled;
    private boolean welcomeSound;
    private boolean nowPlayingEnabled;
    private long nowPlayingIntervalTicks;
    private boolean defaultStopBackgroundMusic;
    private boolean resumeBackgroundMusic;
    private boolean packEnabled;
    private int packPort;
    private String packPublicUrl;
    private boolean packForce;
    private boolean packSendOnJoin;
    private Material discMaterial;
    private float jukeboxRange;

    public Settings(SnowyVinyl plugin) {
        this.plugin = plugin;
    }

    /**
     * 重新读取 config.yml。注意调用前会先执行 {@code plugin.reloadConfig()}，
     * 它负责重新解析磁盘上的文件。
     */
    public void reload() {
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        // getXxx(路径, 默认值)：路径写错或玩家删掉这一项时用默认值，插件不会崩。
        debug = cfg.getBoolean("debug", false);
        // 语言代码：对应数据目录 lang/<language>.yml（可见文本都在语言文件里）
        language = cfg.getString("language", "zh_cn");

        welcomeEnabled = cfg.getBoolean("welcome.enabled", true);
        welcomeSound = cfg.getBoolean("welcome.sound", true);

        nowPlayingEnabled = cfg.getBoolean("now-playing.enabled", true);
        // 周期必须 >= 1 tick，否则调度器会抛异常
        nowPlayingIntervalTicks = Math.max(1L, cfg.getLong("now-playing.interval-ticks", 20L));

        // 玩家没有单独设置过"停止背景音乐"时用这个默认值
        defaultStopBackgroundMusic = cfg.getBoolean("preferences.stop-background-music-default", true);
        // 唱片结束/停止后是否由插件主动补播一首原版背景音乐
        resumeBackgroundMusic = cfg.getBoolean("preferences.resume-background-music-after-record", true);

        packEnabled = cfg.getBoolean("resource-pack.enabled", true);
        packPort = Math.max(1, Math.min(65535, cfg.getInt("resource-pack.port", 8766)));
        packPublicUrl = cfg.getString("resource-pack.public-url", "http://127.0.0.1:8766");
        packForce = cfg.getBoolean("resource-pack.force", false);
        packSendOnJoin = cfg.getBoolean("resource-pack.send-on-join", true);

        // 唱片物品材质：配错或不是物品材质时退回默认的 MUSIC_DISC_PIGSTEP
        Material configured = Material.matchMaterial(cfg.getString("disc-item.material", "MUSIC_DISC_PIGSTEP"));
        discMaterial = (configured != null && configured.isItem()) ? configured : Material.MUSIC_DISC_PIGSTEP;
        // 唱片机播放的可听距离（格）：写进 jukebox_song 的 sound_event.range
        jukeboxRange = (float) Math.max(1.0, Math.min(256.0, cfg.getDouble("jukebox.range", 32.0)));
    }

    /**
     * 读取语言文件 messages 段里的一条消息文本（未加前缀、未解析 MiniMessage）。
     *
     * @param key messages 下的键名，例如 "no-permission"
     */
    public String message(String key) {
        return plugin.getLanguage().get("messages." + key);
    }

    // ---- 只读 getters ----

    public boolean debug() {
        return debug;
    }

    public boolean welcomeEnabled() {
        return welcomeEnabled;
    }

    public String welcomeMessage() {
        return plugin.getLanguage().get("welcome.message");
    }

    public boolean welcomeSound() {
        return welcomeSound;
    }

    public boolean nowPlayingEnabled() {
        return nowPlayingEnabled;
    }

    public long nowPlayingIntervalTicks() {
        return nowPlayingIntervalTicks;
    }

    public String nowPlayingFormat() {
        return plugin.getLanguage().get("now-playing.format");
    }

    public boolean defaultStopBackgroundMusic() {
        return defaultStopBackgroundMusic;
    }

    public boolean resumeBackgroundMusic() {
        return resumeBackgroundMusic;
    }

    public String songMenuTitle() {
        return plugin.getLanguage().get("song-menu.title");
    }

    public boolean packEnabled() {
        return packEnabled;
    }

    public int packPort() {
        return packPort;
    }

    public String packPublicUrl() {
        return packPublicUrl;
    }

    public String packPrompt() {
        return plugin.getLanguage().get("resource-pack.prompt");
    }

    public boolean packForce() {
        return packForce;
    }

    public boolean packSendOnJoin() {
        return packSendOnJoin;
    }


    public Material discMaterial() {
        return discMaterial;
    }

    public float jukeboxRange() {
        return jukeboxRange;
    }


    public String messagesPrefix() {
        return plugin.getLanguage().get("messages.prefix");
    }

    /** 当前 config.yml 里设置的语言代码（lang/<代码>.yml）。 */
    public String language() {
        return language;
    }
}
