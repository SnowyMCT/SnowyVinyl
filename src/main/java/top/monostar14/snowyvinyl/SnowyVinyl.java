package top.monostar14.snowyvinyl;

import org.bstats.bukkit.Metrics;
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

public final class SnowyVinyl extends JavaPlugin {

    private Settings settings;
    private LanguageService language;
    private PreferenceService preferences;
    private SongLibrary songs;
    private PlaybackService playback;
    private ResourcePackService resourcePack;
    private JukeboxPackService jukebox;
    private GuiManager gui;

    @Override
    public void onEnable() {
        int pluginId = 36144;
        Metrics metrics = new Metrics(this, pluginId);

        // 释放默认 config.yml（磁盘上已有则不覆盖）并读取配置
        saveDefaultConfig();
        settings = new Settings(this);
        settings.reload();

        // 按依赖顺序初始化各服务：被依赖的放前面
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

    }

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

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
    }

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
