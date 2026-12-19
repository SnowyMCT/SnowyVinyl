package top.monostar14.snowyvinyl.gui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.config.LanguageService;
import top.monostar14.snowyvinyl.service.SongInfo;
import top.monostar14.snowyvinyl.service.SongLibrary;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * 歌曲菜单：由曲库自动生成，不再使用 gui/vinyl-menu.yml。
 *
 * <p>所有文字都来自语言文件（lang/&lt;语言&gt;.yml 的 song-menu.*），
 * 代码只负责把 <name>/<author>/<duration>/<source>/<id>/<page>/<pages> 这些占位符替换成实际内容。
 *
 * <p>布局（3 行箱子）：
 * <pre>
 * #########
 * #abcdefg#   ← 本页最多 7 首歌
 * #&lt;     &gt;#   ← 上一页 / 下一页（只有多页时才出现）
 * </pre>
 *
 * <p>每个歌曲物品的点击动作是 {@code play:<id>}，翻页动作是 {@code songpage:<页码>}，
 * 都由 {@link top.monostar14.snowyvinyl.listener.GuiListener} 统一处理。
 */
public final class SongMenu {

    /** 每页能放的歌曲数量（中间一行去掉边框共 7 格）。 */
    private static final int PAGE_SIZE = 7;

    /** 中间一行可用的格子字符。 */
    private static final char[] SLOT_KEYS = {'a', 'b', 'c', 'd', 'e', 'f', 'g'};

    private SongMenu() {
    }

    /** 打开歌曲菜单的某一页（页码越界会被自动夹到 0..pages-1）。 */
    public static void open(SnowyVinyl plugin, Player player, int page) {
        SongLibrary library = plugin.getSongLibrary();
        LanguageService lang = plugin.getLanguage();
        List<SongInfo> songs = library.songs();

        // 没有歌曲时给一个空状态界面，告诉玩家怎么导入
        if (songs.isEmpty()) {
            Map<Character, GuiItemDefinition> items = new HashMap<>();
            items.put('#', border());
            items.put('x', new GuiItemDefinition(Material.BARRIER, null,
                    lang.get("song-menu.empty.name"),
                    lang.getList("song-menu.empty.lore"),
                    false, null, List.of()));
            GuiDefinition empty = GuiDefinition.of("song-menu", lang.get("song-menu.title"),
                    List.of("#########", "#   x   #", "#########"), items);
            new ConfigurableMenu(plugin, empty, player).open(player);
            return;
        }

        int pages = (songs.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        int safePage = Math.max(0, Math.min(pages - 1, page));

        Map<Character, GuiItemDefinition> items = new HashMap<>();
        items.put('#', border());

        // 本页歌曲
        int start = safePage * PAGE_SIZE;
        int count = Math.min(PAGE_SIZE, songs.size() - start);
        for (int i = 0; i < count; i++) {
            items.put(SLOT_KEYS[i], songItem(lang, songs.get(start + i)));
        }

        // 翻页按钮
        if (safePage > 0) {
            items.put('<', navItem(lang.get("song-menu.nav.prev"), lang.get("song-menu.nav.lore"),
                    "songpage:" + (safePage - 1)));
        }
        if (safePage < pages - 1) {
            items.put('>', navItem(lang.get("song-menu.nav.next"), lang.get("song-menu.nav.lore"),
                    "songpage:" + (safePage + 1)));
        }

        String title = lang.get("song-menu.title");
        if (pages > 1) {
            title += lang.get("song-menu.page-suffix")
                    .replace("<page>", String.valueOf(safePage + 1))
                    .replace("<pages>", String.valueOf(pages));
        }
        GuiDefinition definition = GuiDefinition.of("song-menu", title,
                List.of("#########", "#abcdefg#", "#<     >#"), items);
        new ConfigurableMenu(plugin, definition, player).open(player);
    }

    private static GuiItemDefinition border() {
        return new GuiItemDefinition(Material.GRAY_STAINED_GLASS_PANE, null, " ", List.of(), false, null, List.of());
    }

    private static GuiItemDefinition songItem(LanguageService lang, SongInfo song) {
        // 歌名/作者/来源属于"玩家输入/文件名"，先转义尖括号再替换占位符，避免被当 MiniMessage 标签解析
        String name = escape(song.name());
        String author = song.author().isBlank() ? escape(lang.get("messages.unknown-artist")) : escape(song.author());
        String duration = escape(song.durationText());
        String source = escape(song.type().label());
        String id = escape(song.id());

        String displayName = fill(lang.get("song-menu.item.name"), name, author, duration, source, id);
        List<String> lore = lang.getList("song-menu.item.lore").stream()
                .map(line -> fill(line, name, author, duration, source, id))
                .toList();
        return new GuiItemDefinition(Material.MUSIC_DISC_CAT, null, displayName, lore, true, null,
                List.of("play:" + song.id()));
    }

    private static GuiItemDefinition navItem(String label, String lore, String action) {
        return new GuiItemDefinition(Material.ARROW, null, label, List.of(lore), false, null, List.of(action));
    }

    /** 替换歌曲物品模板里的占位符。 */
    private static String fill(String template, String name, String author, String duration, String source, String id) {
        return template
                .replace("<name>", name)
                .replace("<author>", author)
                .replace("<duration>", duration)
                .replace("<source>", source)
                .replace("<id>", id);
    }

    private static String escape(String input) {
        return input == null ? "" : input.replace("<", "＜").replace(">", "＞");
    }
}
