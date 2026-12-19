package top.monostar14.snowyvinyl.listener;

import java.util.List;
import java.util.Locale;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.gui.ConfigurableMenu;
import top.monostar14.snowyvinyl.gui.GuiManager;
import top.monostar14.snowyvinyl.gui.SongMenu;
import top.monostar14.snowyvinyl.service.PreferenceService;
import top.monostar14.snowyvinyl.service.PlaybackService;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.service.SongLibrary;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * 所有可配置菜单共用的点击监听器：把点击翻译成配置里写的动作。
 *
 * <p>支持的动作（格式 "类型:参数"）：
 * <ul>
 *   <li>{@code close} —— 关闭菜单；</li>
 *   <li>{@code open:&lt;菜单id&gt;} —— 打开 gui/*.yml 里定义的菜单；</li>
 *   <li>{@code play:&lt;歌曲id&gt;} —— 播放曲库里的一首歌（.ogg 资源包或 .nbs 音符盒都走 PlaybackService）；</li>
 *   <li>{@code songpage:&lt;页码&gt;} —— 跳到自动歌曲菜单的某一页；</li>
 *   <li>{@code toggle:stop-background-music} —— 切换"播放时停止背景音乐"开关并重绘菜单。</li>
 * </ul>
 */
public final class GuiListener implements Listener {

    private final SnowyVinyl plugin;

    public GuiListener(SnowyVinyl plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof ConfigurableMenu menu)) {
            return;
        }
        event.setCancelled(true);

        if (event.getClickedInventory() == null || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!event.getClickedInventory().equals(event.getView().getTopInventory())) {
            return;
        }

        // 一个物品可以配置多个动作，按顺序执行
        for (String action : menu.actionsAt(event.getRawSlot())) {
            perform(player, menu, action);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ConfigurableMenu) {
            event.setCancelled(true);
        }
    }

    /** 执行一个动作字符串，例如 "play:cat"。 */
    private void perform(Player player, ConfigurableMenu menu, String action) {
        String[] parts = action.split(":", 2);
        String type = parts[0].toLowerCase(Locale.ROOT);
        String arg = parts.length > 1 ? parts[1].trim() : "";

        switch (type) {
            case "close" -> player.closeInventory();

            case "open" -> plugin.getGui().open(arg, player);

            case "play" -> {
                SongLibrary library = plugin.getSongLibrary();
                SongInfo song = library.get(arg);
                if (song == null) {
                    plugin.getLogger().warning("GUI 动作 play:" + arg + " 引用了不存在的歌曲 id");
                    return;
                }
                boolean started = plugin.getPlayback().play(player, song);
                if (!started) {
                    Messages.sendRaw(player, plugin.getLanguage().get("messages.play-failed"),
                            Messages.p("id", song.id()));
                    return;
                }
                Messages.send(player, plugin.getSettings(), "play-started", Messages.p("record", song.name()));
            }

            case "songpage" -> {
                try {
                    SongMenu.open(plugin, player, Integer.parseInt(arg));
                } catch (NumberFormatException e) {
                    plugin.getLogger().warning("GUI 动作 songpage 的页码无效: " + arg);
                }
            }

            case "toggle" -> {
                if (!arg.equalsIgnoreCase("stop-background-music")) {
                    plugin.getLogger().warning("未知的 toggle key: " + arg);
                    return;
                }
                boolean enabled = plugin.getPreferences()
                        .toggleStopBackgroundMusic(player);
                // 状态变了：重新渲染整张菜单，材质/名字/描述/光泽都会按新状态重建
                menu.render();
                Messages.send(player, plugin.getSettings(),
                        enabled ? "preference-background-music-on" : "preference-background-music-off");
            }

            default -> plugin.getLogger().warning("未知的 GUI 动作: " + action);
        }
    }
}
