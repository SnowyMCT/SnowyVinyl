package top.monostar14.snowyvinyl.service;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.service.PreferenceService;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * 播放服务：记录"每个玩家正在听哪首歌"、负责切歌/结束播放，并用定时任务刷新动作栏提示。
 *
 * <p>播放方式：{@code player.playSound(玩家, song.soundKey(), SoundCategory.RECORDS, 1, 1)}，
 * 声音来自插件生成的资源包（客户端必须已接受资源包，否则听不到但不报错）。
 *
 * <p><b>关于"切歌 / 结束 / 背景音乐"，有三个关键点：</b>
 * <ol>
 *   <li>同一时间每个玩家只能有一首在播：播放新歌前先停掉上一首，否则两首歌叠加；</li>
 *   <li>开启"播放时停止背景音乐"后，每周期发一次 {@code stopSound(SoundCategory.MUSIC)} 压住原版音乐；</li>
 *   <li>"结束"：按时长到点结束，或 /vinyl stop 立刻结束；结束时收起动作栏、解除压制并补播一首原版背景音乐
 *       （见 {@link #restoreBackgroundMusic}）。</li>
 * </ol>
 *
 * <p>「唱片 + 唱片机」则由原版处理（见 {@code JukeboxPackService} 与 {@code DiscItem}），不走这个类。
 */
public final class PlaybackService {

    private record Playback(SongInfo song, long endsAt) {
    }

    private final SnowyVinyl plugin;

    /** 玩家 UUID -> 当前播放状态。 */
    private final Map<UUID, Playback> nowPlaying = new ConcurrentHashMap<>();

    /** 上一周期被我们压住原版背景音乐的玩家；用来发现"偏好被关掉"时补播音乐。 */
    private final Set<UUID> suppressed = ConcurrentHashMap.newKeySet();

    /**
     * 原版主世界背景音乐候选列表，恢复背景音乐时从中随机挑一首。
     * 1.21 起 Sound 变成注册表接口，values()/name() 已废弃，所以直接写常量。
     */
    private static final List<Sound> OVERWORLD_MUSIC = List.of(
            Sound.MUSIC_OVERWORLD_FOREST,
            Sound.MUSIC_OVERWORLD_MEADOW,
            Sound.MUSIC_OVERWORLD_SNOWY_SLOPES,
            Sound.MUSIC_OVERWORLD_CHERRY_GROVE,
            Sound.MUSIC_OVERWORLD_GROVE,
            Sound.MUSIC_OVERWORLD_LUSH_CAVES,
            Sound.MUSIC_OVERWORLD_SWAMP,
            Sound.MUSIC_OVERWORLD_JUNGLE,
            Sound.MUSIC_OVERWORLD_DESERT,
            Sound.MUSIC_OVERWORLD_OLD_GROWTH_TAIGA);

    /** 定时任务句柄。 */
    private ScheduledTask task;

    public PlaybackService(SnowyVinyl plugin) {
        this.plugin = plugin;
    }


    /** 停服/卸载：取消定时任务，停掉所有玩家的声音并清空状态。 */
    public void shutdown() {
        cancelTask();
        // 停服时把还在播的歌停掉，避免插件卸载后声音还在响
        for (Map.Entry<UUID, Playback> entry : nowPlaying.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null) {
                stopSound(player, entry.getValue());
            }
        }
        nowPlaying.clear();
        suppressed.clear();
    }

    /** 按当前配置（重新）启动定时任务；/vinyl reload 后也会调用。 */
    public void restartTask() {
        cancelTask();
        // 即使关闭了动作栏提示也要跑任务：自然结束检查、背景音乐压制/补播都在这里
        long period = plugin.getSettings().nowPlayingIntervalTicks();
        task = plugin.getServer().getGlobalRegionScheduler()
                .runAtFixedRate(plugin, scheduled -> tick(), period, period);
    }

    private void cancelTask() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    /**
     * 让玩家开始播放一首歌（切歌的唯一入口）。
     *
     * @return 是否成功开始
     */
    public boolean play(Player player, SongInfo song) {
        // 切歌：先停掉上一首，避免两首叠加
        Playback previous = nowPlaying.remove(player.getUniqueId());
        if (previous != null) {
            stopSound(player, previous);
        }

        // 资源包里的自定义声音事件 snowyvinyl:music.<id>
        player.playSound(player, song.soundKey(), SoundCategory.RECORDS, 1.0f, 1.0f);

        long endsAt = song.durationSeconds() > 0
                ? System.nanoTime() + song.durationSeconds() * 1_000_000_000L
                : Long.MAX_VALUE;
        nowPlaying.put(player.getUniqueId(), new Playback(song, endsAt));

        // 开启"播放时停止背景音乐"的话，立刻把正在放的原版音乐停掉（后续每周期持续压制）
        if (plugin.getPreferences().stopBackgroundMusic(player)) {
            player.stopSound(SoundCategory.MUSIC);
        }

        if (plugin.getSettings().debug()) {
            plugin.getLogger().info("[DEBUG] " + player.getName() + " 开始播放 " + song.id()
                    + "（时长 " + song.durationSeconds() + "s）"
                    + (previous != null ? "，已停止上一首 " + previous.song().id() : ""));
        }
        return true;
    }

    /**
     * 主动停止玩家当前播放（/vinyl stop、退服时调用）。
     *
     * @return 之前正在播放的歌；没有在播放返回 null
     */
    public SongInfo stop(Player player) {
        Playback removed = nowPlaying.remove(player.getUniqueId());
        if (removed == null) {
            return null;
        }
        stopSound(player, removed);
        player.sendActionBar(Component.empty());
        // 解除过压制就补回原版背景音乐
        if (suppressed.remove(player.getUniqueId())
                && plugin.getPreferences().stopBackgroundMusic(player)) {
            restoreBackgroundMusic(player);
        }
        return removed.song();
    }

    /** 查询玩家当前播放的歌，没有返回 null。 */
    public SongInfo current(Player player) {
        Playback playback = nowPlaying.get(player.getUniqueId());
        return playback == null ? null : playback.song();
    }

    /** 真正停掉声音（资源包声音按声音 id + 分类停）。 */
    private void stopSound(Player player, Playback playback) {
        player.stopSound(playback.song().soundKey(), SoundCategory.RECORDS);
    }

    /** 歌曲结束（自然播完）：清理状态、收动作栏、解除压制并补播背景音乐。 */
    private void finish(Player player, Playback playback) {
        stopSound(player, playback);
        player.sendActionBar(Component.empty());
        if (suppressed.remove(player.getUniqueId())
                && plugin.getPreferences().stopBackgroundMusic(player)) {
            restoreBackgroundMusic(player);
        }
        if (plugin.getSettings().debug()) {
            plugin.getLogger().info("[DEBUG] " + player.getName() + " 播放结束: " + playback.song().id());
        }
    }

    /**
     * 主动补播一首原版背景音乐。
     *
     * <p>客户端每收到一次 stopSound(MUSIC) 就会把下一首背景音乐的随机计时器重置为 1~11 分钟，
     * 所以解除压制时直接播一首原版主世界音乐，让背景音乐立刻回来。
     */
    public void restoreBackgroundMusic(Player player) {
        if (!plugin.getSettings().resumeBackgroundMusic() || OVERWORLD_MUSIC.isEmpty()) {
            return;
        }
        Sound track = OVERWORLD_MUSIC.get(ThreadLocalRandom.current().nextInt(OVERWORLD_MUSIC.size()));
        player.playSound(player, track, SoundCategory.MUSIC, 1.0f, 1.0f);
    }

    /**
     * 定时任务：结束检查 → 背景音乐压制 → 动作栏刷新 → 清理下线玩家。
     */
    private void tick() {
        if (nowPlaying.isEmpty()) {
            return;
        }

        long now = System.nanoTime();
        boolean showActionBar = plugin.getSettings().nowPlayingEnabled();
        String format = plugin.getSettings().nowPlayingFormat();
        PreferenceService preferences = plugin.getPreferences();

        Iterator<Map.Entry<UUID, Playback>> it = nowPlaying.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Playback> entry = it.next();
            UUID uuid = entry.getKey();

            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                it.remove();
                suppressed.remove(uuid);
                continue;
            }

            Playback playback = entry.getValue();

            // 结束判定：到时长
            if (now >= playback.endsAt()) {
                it.remove();
                finish(player, playback);
                continue;
            }

            // 背景音乐压制 / 偏好被关掉时补播
            if (preferences.stopBackgroundMusic(player)) {
                player.stopSound(SoundCategory.MUSIC);
                suppressed.add(uuid);
            } else if (suppressed.remove(uuid)) {
                restoreBackgroundMusic(player);
            }

            if (!showActionBar) {
                continue;
            }

            SongInfo song = playback.song();
            Component bar = Messages.parse(format,
                    Messages.p("record", song.name()),
                    Messages.p("artist", song.author().isBlank() ? "-" : song.author()));
            player.sendActionBar(bar);
        }
    }
}
