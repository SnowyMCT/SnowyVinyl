package top.monostar14.snowyvinyl.listener;

import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.service.ResourcePackService;
import top.monostar14.snowyvinyl.service.PlaybackService;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * 玩家连接相关的事件监听器：进服欢迎 + 退服时清理播放状态。
 *
 * <p>写监听器的几个要点：
 * <ul>
 *   <li>类实现 {@link Listener}，方法上加 {@code @EventHandler}；</li>
 *   <li>参数类型决定监听什么事件，所以一个类里可以放多个不相关的事件；</li>
 *   <li>构造器注入插件实例（不要用 static 字段保存插件，热重载会出问题）；</li>
 *   <li>事件监听器默认在主线程执行，可以直接操作玩家和世界；</li>
 *   <li>只做"轻量"的事：耗时操作（读写文件、网络）请丢到异步任务里，
 *       但**异步线程里不能直接操作 Bukkit API**（例如把玩家传送、改方块）。</li>
 * </ul>
 */
public final class PlayerListener implements Listener {

    private final SnowyVinyl plugin;

    public PlayerListener(SnowyVinyl plugin) {
        this.plugin = plugin;
    }

    /** 玩家进服：按配置发送欢迎语、播放提示音。 */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!plugin.getSettings().welcomeEnabled()) {
            return;
        }

        Player player = event.getPlayer();

        // 欢迎语写在 config.yml 的 welcome.message 里，这里把 <player> 占位符替换成玩家名
        String raw = plugin.getSettings().welcomeMessage();
        if (raw != null && !raw.isBlank()) {
            // 前缀 + 欢迎语一起解析；玩家名用 Placeholder.unparsed 插入，会被当作纯文本
            player.sendMessage(Messages.parse(
                    plugin.getSettings().messagesPrefix() + raw,
                    Messages.p("player", player.getName())));
        }

        if (plugin.getSettings().welcomeSound()) {
            // playSound(接收者, 音效, 音量, 音调)
            player.playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        }

        // 玩家进服时下发音乐资源包（.ogg 歌曲靠它才能听到）
        if (plugin.getSettings().packSendOnJoin()) {
            plugin.getResourcePack().sendPack(player);
        }
    }

    /**
     * 玩家退服：清掉他的播放状态。
     * 其实 PlaybackService 的定时任务也会兜底清理离线玩家，
     * 但在这里主动清理可以让状态立刻消失，也让意图更清楚。
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        plugin.getPlayback().stop(event.getPlayer());
    }
}
