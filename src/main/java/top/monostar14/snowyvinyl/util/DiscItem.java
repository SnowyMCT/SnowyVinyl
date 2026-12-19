package top.monostar14.snowyvinyl.util;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.JukeboxSong;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.JukeboxPlayable;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.util.ItemStacks;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * "唱片"物品：把一首歌做成一张可以放进原版唱片机（Jukebox）的唱片。
 *
 * <p>1.21+ 原版机制：物品带 {@code jukebox_playable} 数据组件（指向注册表里的
 * {@code snowyvinyl:&lt;id&gt;} 这首歌的 jukebox_song 条目）时，玩家右键唱片机就会把唱片塞进去，
 * 唱片机按条目里的 sound_event 播放声音（来自本插件生成的资源包，所以是原曲），
 * 并自动暂停原版背景音乐、显示"正在播放"提示、比较器输出信号——全部由原版完成。
 *
 * <p>条目由 {@link top.monostar14.snowyvinyl.service.JukeboxPackService} 通过数据包注册；
 * 所以创建唱片前必须先能用 {@link JukeboxPackService#songFor} 查到该歌曲。
 */
public final class DiscItem {

    private DiscItem() {
    }

    /**
     * 生成一张绑定到某首歌的唱片物品。
     *
     * @param jukeboxSong 注册表里的唱片机歌曲（用 JukeboxPackService#songFor 获取）
     * @return 唱片物品；jukeboxSong 为 null 时返回 null
     */
    public static ItemStack create(SnowyVinyl plugin, SongInfo song, JukeboxSong jukeboxSong) {
        if (jukeboxSong == null) {
            return null;
        }
        // 名字和 lore 都来自语言文件（lang/<语言>.yml 的 disc.item.*），只替换占位符
        String nameTemplate = plugin.getLanguage().get("disc.item.name");
        String loreId = escape(song.id());
        String loreDuration = escape(song.durationText());
        String displayName = nameTemplate.replace("<name>", escape(song.name()));
        List<Component> lore = plugin.getLanguage().getList("disc.item.lore").stream()
                .map(line -> Messages.parse(line.replace("<id>", loreId).replace("<duration>", loreDuration)
                        .replace("<name>", escape(song.name()))))
                .toList();
        ItemStack item = ItemStacks.create(plugin.getSettings().discMaterial(),
                Messages.parse(displayName), lore, true);

        // 关键：写入 jukebox_playable 组件，原版唱片机才能接收并播放
        item.setData(DataComponentTypes.JUKEBOX_PLAYABLE, JukeboxPlayable.jukeboxPlayable(jukeboxSong));

        // 原版会给带 jukebox_playable 的物品自动加一行"♫ 歌曲描述"的提示（看起来像原版唱片的 lore）。
        // 用 tooltip_display 组件把 jukebox_playable 这一项从提示里隐藏掉：
        // 只隐藏这一条，物品名和我们自己写的 lore 仍然正常显示，成品就是"本插件发行的唱片"。
        item.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay()
                .addHiddenComponents(DataComponentTypes.JUKEBOX_PLAYABLE)
                .build());

        // 顺手在 PDC 里记一份歌曲 id，方便以后做统计/识别（不影响原版唱片机）
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, "song_id"),
                    PersistentDataType.STRING, song.id());
            item.setItemMeta(meta);
        }
        return item;
    }

    private static String escape(String input) {
        return input == null ? "" : input.replace("<", "＜").replace(">", "＞");
    }
}
