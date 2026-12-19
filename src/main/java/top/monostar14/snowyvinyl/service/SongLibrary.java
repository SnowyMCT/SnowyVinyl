package top.monostar14.snowyvinyl.service;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.util.OggProbe;

/**
 * 歌曲库：管理 plugins/SnowyVinyl/musics 里的歌曲文件，负责"导入"和持久化。
 *
 * <p>流程：
 * <ol>
 *   <li>把 .ogg 文件丢进 musics 文件夹；</li>
 *   <li>执行 /vinyl import：扫描文件夹、解析时长、写入 songs.yml；</li>
 *   <li>ResourcePackService 把这些 .ogg 打包成资源包下发给客户端；</li>
 *   <li>JukeboxPackService 给每首歌生成 jukebox_song 数据包条目，供"唱片 + 唱片机"播放；</li>
 *   <li>菜单 /vinyl menu 与 /vinyl play &lt;id&gt; 直接读这个库。</li>
 * </ol>
 *
 * <p>id 规则：文件名去扩展名 → 转小写 → 只保留 [a-z0-9_]，空则用 "song"，数字开头补 "s"。
 * 例如 "My Song (Live).ogg" → "my_song__live_"。
 */
public final class SongLibrary {

    private final SnowyVinyl plugin;

    /** 按名字排序的歌曲表（排序后的结果在导入/加载时生成）。 */
    private final Map<String, SongInfo> library = new LinkedHashMap<>();

    public SongLibrary(SnowyVinyl plugin) {
        this.plugin = plugin;
    }


    /** 启动初始化：建好 musics 文件夹并读取 songs.yml。 */
    public void init() {
        musicFolder().mkdirs();
        load();
    }

    /** 歌曲文件夹 plugins/SnowyVinyl/musics */
    public File musicFolder() {
        return new File(plugin.getDataFolder(), "musics");
    }

    /** 歌曲对应的磁盘文件。 */
    public File fileOf(SongInfo song) {
        return new File(musicFolder(), song.fileName());
    }

    /** 所有歌曲（不可变、按显示名排序）。 */
    public List<SongInfo> songs() {
        return List.copyOf(library.values());
    }

    /** 按 id 查歌，找不到返回 null。 */
    public SongInfo get(String id) {
        if (id == null) {
            return null;
        }
        return library.get(id.toLowerCase(Locale.ROOT));
    }

    public int size() {
        return library.size();
    }

    /** 可用 id 列表，给 Tab 补全用。 */
    public List<String> ids() {
        return new ArrayList<>(library.keySet());
    }

    /** 导入结果统计。 */
    public record ImportResult(int added, int updated, int total, int skipped) {
    }

    /**
     * 扫描 musics 文件夹并导入（.ogg）。
     * 每次导入都会重新解析所有文件，文件改名/替换后重新 import 即可刷新元数据。
     * 文件夹里已经不存在对应文件的旧记录会被移除。
     */
    public ImportResult importAll() {
        File folder = musicFolder();
        folder.mkdirs();
        File[] files = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".ogg"));
        Map<String, SongInfo> old = new HashMap<>(library);
        Map<String, SongInfo> fresh = new LinkedHashMap<>();
        int skipped = 0;

        if (files != null) {
            // 按文件名排序保证每次导入顺序稳定
            List<File> sorted = new ArrayList<>(List.of(files));
            sorted.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));
            for (File file : sorted) {
                SongInfo song = parseFile(file);
                if (song == null) {
                    skipped++;
                    continue;
                }
                String id = song.id();
                int suffix = 2;
                while (fresh.containsKey(id)) {
                    id = song.id() + "_" + suffix++;
                    song = new SongInfo(id, song.name(), song.author(), song.type(), song.fileName(),
                            song.durationSeconds());
                }
                fresh.put(id, song);
            }
        }

        library.clear();
        library.putAll(fresh);
        save();

        int added = 0;
        int updated = 0;
        for (String id : fresh.keySet()) {
            SongInfo before = old.get(id);
            if (before == null) {
                added++;
            } else if (!before.equals(fresh.get(id))) {
                updated++;
            }
        }
        return new ImportResult(added, updated, fresh.size(), skipped);
    }

    /** 解析单个文件为 SongInfo；不支持的格式/解析失败返回 null。 */
    private SongInfo parseFile(File file) {
        String fileName = file.getName();
        String lower = fileName.toLowerCase(Locale.ROOT);
        String baseName = fileName.substring(0, fileName.lastIndexOf('.'));
        String id = slug(baseName);
        if (lower.endsWith(".ogg")) {
            return new SongInfo(id, baseName, "", SongType.OGG, fileName, OggProbe.durationSeconds(file));
        }
        return null;
    }

    /** 文件名 → 合法 id：小写、非 [a-z0-9_] 变下划线、不以数字开头。 */
    private static String slug(String baseName) {
        String s = baseName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        if (s.isEmpty()) {
            return "song";
        }
        if (Character.isDigit(s.charAt(0))) {
            s = "s" + s;
        }
        return s;
    }

    // ------------------------------------------------------------------
    // 持久化：plugins/SnowyVinyl/songs.yml
    // ------------------------------------------------------------------

    private File storageFile() {
        return new File(plugin.getDataFolder(), "songs.yml");
    }

    private void load() {
        library.clear();
        File file = storageFile();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = cfg.getConfigurationSection("songs");
        if (root == null) {
            return;
        }
        for (String id : root.getKeys(false)) {
            String fileName = root.getString(id + ".file", "");
            if (fileName.isBlank() || !new File(musicFolder(), fileName).isFile()) {
                continue; // 文件被删了：记录作废
            }
            library.put(id, new SongInfo(
                    id,
                    root.getString(id + ".name", id),
                    root.getString(id + ".author", ""),
                    SongType.OGG,
                    fileName,
                    root.getInt(id + ".duration", 0)));
        }
        sortLibrary();
    }

    /** 把曲库写回 songs.yml（导入后、停服前调用）。 */
    public void save() {
        YamlConfiguration cfg = new YamlConfiguration();
        for (SongInfo song : library.values()) {
            String path = "songs." + song.id() + ".";
            cfg.set(path + "name", song.name());
            cfg.set(path + "author", song.author());
            cfg.set(path + "type", song.type().name());
            cfg.set(path + "file", song.fileName());
            cfg.set(path + "duration", song.durationSeconds());
        }
        try {
            if (plugin.getDataFolder() != null) {
                plugin.getDataFolder().mkdirs();
            }
            cfg.save(storageFile());
        } catch (IOException e) {
            plugin.getLogger().warning("保存 songs.yml 失败: " + e.getMessage());
        }
    }

    /** 按名字排序重建 library（保持 LinkedHashMap 顺序）。 */
    private void sortLibrary() {
        List<SongInfo> sorted = new ArrayList<>(library.values());
        sorted.sort(Comparator.comparing(SongInfo::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(SongInfo::id));
        library.clear();
        for (SongInfo song : sorted) {
            library.put(song.id(), song);
        }
    }
}
