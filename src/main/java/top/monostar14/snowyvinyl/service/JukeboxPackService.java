package top.monostar14.snowyvinyl.service;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.JukeboxSong;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.service.SongLibrary;

/**
 * 唱片机歌曲（jukebox_song）数据包生成与热重载。
 *
 * <p>原版唱片机在 1.21+ 是数据驱动的：只有注册进 {@code minecraft:jukebox_song} 注册表的歌曲，
 * 唱片物品里带 {@code jukebox_playable} 组件时才能塞进唱片机播放。
 * 插件不能直接把条目写进注册表（那需要在服务器启动前的 bootstrap 阶段），
 * 所以这里生成一个迷你数据包：
 * <pre>
 * &lt;主世界&gt;/datapacks/snowyvinyl/
 *   pack.mcmeta
 *   data/snowyvinyl/jukebox_song/&lt;id&gt;.json
 * </pre>
 * 每条 JSON：
 * <pre>
 * {
 *   "sound_event": {"sound_id": "snowyvinyl:jm.&lt;id&gt;", "range": 32.0},
 *   "description": {"text": "&lt;歌名&gt;"},
 *   "length_in_seconds": 184.0,
 *   "comparator_output": 15
 * }
 * </pre>
 * sound_event 的 sound_id 指向资源包里的 {@code snowyvinyl:jm.<id>} 事件（ResourcePackService 生成）：
 * 它指向同一个 ogg 文件，但 sounds.json 里的 volume 按 jukebox.range/64 缩小。
 * 原因：原版唱片机是用 LevelEvent(1010) 广播给 64 格内所有玩家的，客户端固定用音量 4 播放
 * （可听半径约 64 格），jukebox_song 里的 range 字段对这条路不起作用；
 * 所以只能用资源包音量缩放来缩短可听半径（上限仍是原版的 64 格）。
 *
 * <p>写入/更新后在主线程调用 {@link Bukkit#reloadData()} 让服务器重新加载数据包，
 * 新歌曲不用重启即可注册；之后用 {@link #songFor(SongInfo)} 查注册表确认是否生效。
 */
public final class JukeboxPackService {

    /** 数据包文件夹名（位于世界 datapacks 目录下）。 */
    private static final String PACK_NAME = "snowyvinyl";

    private final SnowyVinyl plugin;

    public JukeboxPackService(SnowyVinyl plugin) {
        this.plugin = plugin;
    }


    /** 启动时下一 tick 同步一次数据包（首次会写盘并 reloadData；内容没变则什么都不做，数据包本身保留在世界上）。 */
    public void scheduleInitialSync() {
        // 放到下一 tick 是为了避免在插件启用过程中调用 reloadData
        Bukkit.getGlobalRegionScheduler().run(plugin, task -> sync());
    }

    /**
     * 按当前曲库生成/更新数据包并热重载。曲库变化（/vinyl import）后调用。
     *
     * @return 数据包内容有变化并执行了 reloadData 时返回 true
     */
    public boolean sync() {
        if (!Bukkit.isPrimaryThread()) {
            // 写数据包 / reloadData 必须在主线程做
            Bukkit.getGlobalRegionScheduler().run(plugin, task -> sync());
            return false;
        }

        SongLibrary library = plugin.getSongLibrary();
        Map<String, String> desired = new HashMap<>();
        for (SongInfo song : library.songs()) {
            desired.put(song.id(), songJson(song));
        }

        File packDir = packFolder();
        File songDir = new File(packDir, "data/snowyvinyl/jukebox_song");
        songDir.mkdirs();

        boolean changed = false;
        // 删除曲库里已经没有的旧条目
        File[] existing = songDir.listFiles((d, name) -> name.endsWith(".json"));
        if (existing != null) {
            for (File f : existing) {
                String id = f.getName().substring(0, f.getName().length() - ".json".length());
                if (!desired.containsKey(id)) {
                    if (f.delete()) {
                        changed = true;
                    }
                }
            }
        }
        // 写/更新每条歌曲的 jukebox_song
        for (Map.Entry<String, String> e : desired.entrySet()) {
            File f = new File(songDir, e.getKey() + ".json");
            if (!f.isFile() || !readText(f).equals(e.getValue())) {
                writeText(f, e.getValue());
                changed = true;
            }
        }
        // pack.mcmeta：supported_formats 放宽范围，避免因为数据包版本号不匹配被判不兼容
        File meta = new File(packDir, "pack.mcmeta");
        // 1.21.11 数据包格式：major 94（新版格式方案要求同时给 min_format / max_format）
        String metaJson = "{\"pack\":{\"pack_format\":94,\"min_format\":94,\"max_format\":94,"
                + "\"description\":\"SnowyVinyl jukebox songs\"}}";
        if (!meta.isFile() || !readText(meta).equals(metaJson)) {
            writeText(meta, metaJson);
            changed = true;
        }

        if (changed) {
            try {
                // 重新加载数据包：会让新的 jukebox_song 进入注册表（不重启即可生效）
                Bukkit.reloadData();
            } catch (Throwable t) {
                plugin.getLogger().warning("重新加载数据包失败: " + t.getMessage());
            }
        }

        // 验证注册结果
        int registered = 0;
        for (SongInfo song : library.songs()) {
            if (songFor(song) != null) {
                registered++;
            }
        }
        if (library.size() == 0) {
            plugin.getLogger().info("唱片机歌曲数据包已就绪（曲库为空，暂无歌曲）。");
        } else if (registered == library.size()) {
            plugin.getLogger().info("唱片机歌曲已注册 " + registered + " 首（数据包 datapacks/"
                    + PACK_NAME + "），/vinyl disc 制作的唱片可放入唱片机播放。");
        } else {
            List<String> pending = pendingIds();
            plugin.getLogger().warning("唱片机歌曲已注册 " + registered + "/" + library.size()
                    + " 首；新导入/改动的歌曲 " + pending + " 需要重启服务器一次才会出现在原版注册表里"
                    + "（/reload 不会重新加载 jukebox_song 注册表）。菜单听歌不受影响。");
        }
        return changed;
    }

    /** 曲库里还没注册进 jukebox_song 注册表的歌曲 id（通常是刚导入、还没重启服务器）。 */
    public List<String> pendingIds() {
        SongLibrary library = plugin.getSongLibrary();
        List<String> pending = new ArrayList<>();
        for (SongInfo song : library.songs()) {
            if (songFor(song) == null) {
                pending.add(song.id());
            }
        }
        return pending;
    }

    /** 查某首歌在注册表里的 JukeboxSong；未注册返回 null。 */
    public JukeboxSong songFor(SongInfo song) {
        return RegistryAccess.registryAccess()
                .getRegistry(RegistryKey.JUKEBOX_SONG)
                .get(new NamespacedKey(plugin, song.id()));
    }

    /** 主世界世界文件夹下的 datapacks/snowyvinyl。 */
    private File packFolder() {
        World world = plugin.getServer().getWorlds().get(0);
        return new File(world.getWorldFolder(), "datapacks/" + PACK_NAME);
    }

    /** 生成一首歌的 jukebox_song JSON。 */
    private String songJson(SongInfo song) {
        String description = jsonEscape(stripColor(song.name()));
        float length = Math.max(0.5f, song.durationSeconds());
        return "{"
                + "\"comparator_output\":15,"
                + "\"description\":{\"text\":\"" + description + "\"},"
                + "\"length_in_seconds\":" + length + ","
                + "\"sound_event\":{\"sound_id\":\"" + song.jukeboxSoundKey() + "\",\"range\":" + plugin.getSettings().jukeboxRange() + "}"
                + "}";
    }

    /** 去掉 MiniMessage/颜色符号，只留纯文本（description 字段用）。 */
    private static String stripColor(String s) {
        if (s == null) {
            return "";
        }
        return s.replaceAll("&[0-9a-fk-orA-FK-OR]", "").replaceAll("<[^>]+>", "");
    }

    private static String jsonEscape(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    private static String readText(File f) {
        try {
            return Files.readString(f.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }

    private static void writeText(File f, String text) {
        try {
            f.getParentFile().mkdirs();
            Files.writeString(f.toPath(), text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            // 写失败会在后面的注册校验里体现为 0 首注册
        }
    }

    /** 当前数据包目录下有哪些歌曲 id（给清理/调试用）。 */
    public Set<String> generatedIds() {
        Set<String> ids = new HashSet<>();
        File[] files = new File(packFolder(), "data/snowyvinyl/jukebox_song")
                .listFiles((d, name) -> name.endsWith(".json"));
        if (files != null) {
            for (File f : files) {
                ids.add(f.getName().substring(0, f.getName().length() - ".json".length()));
            }
        }
        return ids;
    }
}
