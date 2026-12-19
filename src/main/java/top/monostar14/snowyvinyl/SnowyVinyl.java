package top.monostar14.snowyvinyl;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import top.monostar14.snowyvinyl.command.VinylCommand;
import top.monostar14.snowyvinyl.command.DiscSubCommand;
import top.monostar14.snowyvinyl.command.HelpSubCommand;
import top.monostar14.snowyvinyl.command.ImportSubCommand;
import top.monostar14.snowyvinyl.command.MenuSubCommand;
import top.monostar14.snowyvinyl.command.PlaySubCommand;
import top.monostar14.snowyvinyl.command.ReloadSubCommand;
import top.monostar14.snowyvinyl.command.SettingsSubCommand;
import top.monostar14.snowyvinyl.command.StatusSubCommand;
import top.monostar14.snowyvinyl.command.StopSubCommand;
import top.monostar14.snowyvinyl.config.Settings;
import top.monostar14.snowyvinyl.gui.GuiManager;
import top.monostar14.snowyvinyl.service.JukeboxPackService;
import top.monostar14.snowyvinyl.config.LanguageService;
import top.monostar14.snowyvinyl.listener.GuiListener;
import top.monostar14.snowyvinyl.listener.PlayerListener;
import top.monostar14.snowyvinyl.service.ResourcePackService;
import top.monostar14.snowyvinyl.service.PreferenceService;
import top.monostar14.snowyvinyl.service.PlaybackService;
import top.monostar14.snowyvinyl.service.SongLibrary;

/**
 * SnowyVinyl 插件主类。
 *
 * <p>主类只负责两件事：<b>初始化各个服务</b>（按依赖顺序）和<b>在停用时按逆序收尾</b>。
 * 具体功能都在各自的服务类里：
 * <ul>
 *   <li>{@link Settings} —— 读取 config.yml；</li>
 *   <li>{@link LanguageService} —— 可见文本（lang/&lt;语言&gt;.yml）；</li>
 *   <li>{@link PreferenceService} —— 每个玩家的个人偏好（players.yml）；</li>
 *   <li>{@link SongLibrary} —— musics 文件夹的歌曲库（songs.yml）；</li>
 *   <li>{@link PlaybackService} —— 菜单点播的播放状态、切歌、动作栏与背景音乐；</li>
 *   <li>{@link ResourcePackService} —— 生成资源包并用内置 HTTP 服务下发；</li>
 *   <li>{@link JukeboxPackService} —— 生成 jukebox_song 数据包（唱片 + 唱片机）；</li>
 *   <li>{@link GuiManager} —— gui/*.yml 驱动的菜单。</li>
 * </ul>
 */
public final class SnowyVinyl extends JavaPlugin {

    private Settings settings;
    private LanguageService language;
    private PreferenceService preferences;
    private SongLibrary songs;
    private PlaybackService playback;
    private ResourcePackService resourcePack;
    private JukeboxPackService jukebox;
    private GuiManager gui;

    /**
     * 服务器启动（或 /reload 之后）调用。此时插件已被加载，可以安全使用 Bukkit API。
     */
    @Override
    public void onEnable() {
        // 1) 释放默认 config.yml（磁盘上已有则不覆盖）并读取配置
        saveDefaultConfig();
        settings = new Settings(this);
        settings.reload();

        // 2) 按依赖顺序初始化各服务：被依赖的放前面
        language = new LanguageService(this);
        language.reload();

        preferences = new PreferenceService(this);
        preferences.load();

        songs = new SongLibrary(this);
        songs.init();

        playback = new PlaybackService(this);
        playback.restartTask();

        resourcePack = new ResourcePackService(this);
        resourcePack.start();

        jukebox = new JukeboxPackService(this);
        jukebox.scheduleInitialSync();

        gui = new GuiManager(this);
        gui.init();

        // 3) 注册事件监听器与 /vinyl 命令
        registerListeners();
        registerCommands();

        getLogger().info("SnowyVinyl 已启用。");
    }

    /**
     * 服务器关闭或插件被卸载时调用。这里必须把"自己启动的东西"停掉：
     * 定时任务、HTTP 服务、播放中的声音，并把内存数据写回磁盘。
     */
    @Override
    public void onDisable() {
        // 逆序收尾：先停依赖别人的服务，再保存数据
        if (gui != null) {
            gui.shutdown();
        }
        if (resourcePack != null) {
            resourcePack.shutdown();
        }
        if (playback != null) {
            playback.shutdown();
        }
        if (songs != null) {
            songs.save();
        }
        if (preferences != null) {
            preferences.save();
        }
        getLogger().info("SnowyVinyl 已卸载。");
    }

    /** 注册事件监听器（Bukkit 在插件停用时自动注销，不需要手动清理）。 */
    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
    }

    /** 创建命令分发器、注册所有子命令，并绑定到 plugin.yml 里声明的 /vinyl。 */
    private void registerCommands() {
        VinylCommand executor = new VinylCommand(this);
        executor.register(
                new HelpSubCommand(executor),
                new PlaySubCommand(),
                new StopSubCommand(),
                new MenuSubCommand(),
                new SettingsSubCommand(),
                new ImportSubCommand(),
                new DiscSubCommand(),
                new StatusSubCommand(),
                new ReloadSubCommand());

        PluginCommand command = getServer().getPluginCommand("vinyl");
        if (command == null) {
            getLogger().severe("plugin.yml 里找不到 vinyl 命令，命令功能不可用！");
            return;
        }
        command.setExecutor(executor);
        command.setTabCompleter(executor);
    }

    // ---- 服务访问器：其它类通过 plugin.getXxx() 拿到对应服务 ----

    public Settings getSettings() {
        return settings;
    }

    public LanguageService getLanguage() {
        return language;
    }

    public PreferenceService getPreferences() {
        return preferences;
    }

    public SongLibrary getSongLibrary() {
        return songs;
    }

    public PlaybackService getPlayback() {
        return playback;
    }

    public ResourcePackService getResourcePack() {
        return resourcePack;
    }

    public JukeboxPackService getJukebox() {
        return jukebox;
    }

    public GuiManager getGui() {
        return gui;
    }
}
