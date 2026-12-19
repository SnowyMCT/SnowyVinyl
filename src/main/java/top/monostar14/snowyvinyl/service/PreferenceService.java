package top.monostar14.snowyvinyl.service;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;

/**
 * 个人偏好服务：保存每个玩家自己的开关（目前是"播放唱片时是否停止背景音乐"）。
 *
 * <p>数据落在插件数据目录的 {@code players.yml} 里，结构：
 * <pre>
 * players:
 *   &lt;玩家UUID&gt;:
 *     stop-background-music: true
 * </pre>
 *
 * <p>为什么单独做一个模块？
 * <ul>
 *   <li>播放逻辑（PlaybackService）只关心"要不要停音乐"，不关心偏好存在哪里；</li>
 *   <li>以后要加新的个人设置，只要在这个类里加一个映射和读写方法；</li>
 *   <li>enable 时读盘、disable 时写盘，符合模块生命周期的约定。</li>
 * </ul>
 */
public final class PreferenceService {

    private final SnowyVinyl plugin;

    /** 玩家 UUID -> 是否在播放唱片时停止背景音乐。没记录过 = 用配置默认值。 */
    private final Map<UUID, Boolean> stopBackgroundMusic = new ConcurrentHashMap<>();

    /** 落盘文件：plugins/SnowyVinyl/players.yml */
    private final File file;

    private YamlConfiguration storage;

    public PreferenceService(SnowyVinyl plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
        this.storage = new YamlConfiguration();
    }



    /** 启动时从 players.yml 读取所有玩家的偏好。文件不存在（首次运行）就当作空。 */
    public void load() {
        stopBackgroundMusic.clear();
        if (!file.exists()) {
            return;
        }
        storage = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection players = storage.getConfigurationSection("players");
        if (players == null) {
            return;
        }
        for (String key : players.getKeys(false)) {
            UUID uuid;
            try {
                // 文件可能被手动编辑过，非法 UUID 跳过这一条而不是让整个插件启动失败
                uuid = UUID.fromString(key);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            stopBackgroundMusic.put(uuid, players.getBoolean(key + ".stop-background-music", false));
        }
    }

    /** 把当前内存状态完整写回文件（每次改设置都会调用，文件很小，直接同步写即可）。 */
    public void save() {
        // 每次重建 players 段，保证文件里不会残留已经删掉的旧记录/旧字段
        storage.set("players", null);
        for (Map.Entry<UUID, Boolean> entry : stopBackgroundMusic.entrySet()) {
            storage.set("players." + entry.getKey() + ".stop-background-music", entry.getValue());
        }
        try {
            if (file.getParentFile() != null) {
                file.getParentFile().mkdirs();
            }
            storage.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("保存 players.yml 失败: " + e.getMessage());
        }
    }

    /** 查询玩家是否开启了"播放唱片时停止背景音乐"；没有记录过时返回配置里的默认值。 */
    public boolean stopBackgroundMusic(Player player) {
        return stopBackgroundMusic.getOrDefault(player.getUniqueId(),
                plugin.getSettings().defaultStopBackgroundMusic());
    }

    /**
     * 切换玩家的该开关并立即存盘。
     *
     * @return 切换之后的新值
     */
    public boolean toggleStopBackgroundMusic(Player player) {
        boolean newValue = !stopBackgroundMusic(player);
        stopBackgroundMusic.put(player.getUniqueId(), newValue);
        save();
        return newValue;
    }
}
