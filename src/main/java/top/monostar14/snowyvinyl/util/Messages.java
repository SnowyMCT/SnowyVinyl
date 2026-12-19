package top.monostar14.snowyvinyl.util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import top.monostar14.snowyvinyl.config.Settings;

/**
 * 文本工具：把配置里的文本变成 Adventure 的 {@link Component} 并发送。
 *
 * <p><b>同时支持两种写法：</b>
 * <ul>
 *   <li>MiniMessage：&lt;red&gt;文字&lt;/red&gt;、&lt;gradient:#8ec5fc:#e0c3fc&gt;...&lt;/gradient&gt;、&lt;#ff0000&gt; 等；</li>
 *   <li>传统 &amp; 颜色编码：&amp;a、&amp;l、&amp;r、&amp;#ff0000，写法与 Bukkit 插件一致。</li>
 * </ul>
 *
 * <p><b>怎么避免两种写法打架：</b>
 * 不是"检测到哪种就选哪种"，而是<b>先把 &amp; 编码转成等价的 MiniMessage 标签，再统一交给
 * MiniMessage 解析</b>。转换时：
 * <ul>
 *   <li>遇到 &amp; 颜色码会先闭合当前所有标签再开新颜色（还原原版"颜色码会清掉格式"的行为，
 *       例如 &amp;a&amp;l红粗&amp;b蓝 → 蓝色不再粗体）；</li>
 *   <li>遇到 MiniMessage 标签（&lt;...&gt;，包括带引号的 &lt;hover:show_text:'...'&gt;）时整段原样跳过，
 *       不会去动标签内部的 &amp;，所以两种写法可以混用且互不干扰；</li>
 *   <li>&amp; 后面不是合法编码字符（如 "A &amp; B"、"R&amp;D"）时保持原样，不会被误伤。</li>
 * </ul>
 *
 * <p>占位符统一用 {@link #p(String, Object)} 传入，内部用
 * {@link Placeholder#unparsed(String, String)}：占位符的值会被当<b>纯文本</b>插入，
 * 不会被再次当作 MiniMessage 标签解析，所以玩家输入是安全的。
 */
public final class Messages {

    /** MiniMessage 实例是线程安全且可复用的，做成静态常量，不用每次 new。 */
    private static final MiniMessage MM = MiniMessage.miniMessage();

    /** 传统 &amp; 颜色码 -> MiniMessage 颜色名。 */
    private static final Map<Character, String> LEGACY_COLORS = new HashMap<>();

    /** 传统 &amp; 格式码 -> MiniMessage 格式标签。 */
    private static final Map<Character, String> LEGACY_FORMATS = Map.of(
            'k', "obfuscated",
            'l', "bold",
            'm', "strikethrough",
            'n', "underlined",
            'o', "italic");

    static {
        LEGACY_COLORS.put('0', "black");
        LEGACY_COLORS.put('1', "dark_blue");
        LEGACY_COLORS.put('2', "dark_green");
        LEGACY_COLORS.put('3', "dark_aqua");
        LEGACY_COLORS.put('4', "dark_red");
        LEGACY_COLORS.put('5', "dark_purple");
        LEGACY_COLORS.put('6', "gold");
        LEGACY_COLORS.put('7', "gray");
        LEGACY_COLORS.put('8', "dark_gray");
        LEGACY_COLORS.put('9', "blue");
        LEGACY_COLORS.put('a', "green");
        LEGACY_COLORS.put('b', "aqua");
        LEGACY_COLORS.put('c', "red");
        LEGACY_COLORS.put('d', "light_purple");
        LEGACY_COLORS.put('e', "yellow");
        LEGACY_COLORS.put('f', "white");
    }

    private Messages() {
        // 工具类，禁止实例化
    }

    /**
     * 解析一段文本：先转换传统 &amp; 编码，再按 MiniMessage 解析。
     * 文本为空时返回空组件，避免 null 传入 Adventure 内部出错。
     */
    public static Component parse(String raw, TagResolver... resolvers) {
        String text = raw == null ? "" : raw;
        return MM.deserialize(legacyToMiniMessage(text), resolvers);
    }

    /** 生成一个"原样插入"的占位符，例如 {@code p("player", "Steve")} 对应文本里的 &lt;player&gt;。 */
    public static TagResolver p(String key, Object value) {
        return Placeholder.unparsed(key, String.valueOf(value));
    }

    /**
     * 取一条配置消息并自动加上前缀。
     * 前缀和正文直接拼在一起解析：因为前缀自身标签是闭合的，两者互不影响。
     */
    public static Component prefixed(Settings settings, String key, TagResolver... resolvers) {
        return parse(settings.messagesPrefix() + settings.message(key), resolvers);
    }

    /** 向命令发送者发送一条带前缀的配置消息。 */
    public static void send(CommandSender to, Settings settings, String key, TagResolver... resolvers) {
        to.sendMessage(prefixed(settings, key, resolvers));
    }

    /** 发送一条直接的文本（不需要走配置，例如临时提示），同样支持 &amp; 编码与 MiniMessage。 */
    public static void sendRaw(CommandSender to, String miniMessage, TagResolver... resolvers) {
        to.sendMessage(parse(miniMessage, resolvers));
    }

    /**
     * 把传统 &amp; 编码（&amp;a、&amp;l、&amp;r、&amp;#rrggbb）转成等价的 MiniMessage 标签。
     *
     * <p>转换规则与原版/ Bukkit 的 {@code translateAlternateColorCodes('&', ...)} 对齐：
     * 颜色码会清掉之前所有格式，格式码叠加，&amp;r 全部重置，结尾自动补闭合标签
     * （因为 MiniMessage 的标签必须成对闭合，否则解析会失败）。
     *
     * <p>遇到 MiniMessage 标签（&lt;...&gt;）时整段复制、不解析其中的 &amp;；
     * &amp; 后跟非法字符时原样保留。
     */
    private static String legacyToMiniMessage(String input) {
        if (input.indexOf('&') < 0) {
            return input; // 快速路径：没有 & 就完全不处理
        }

        StringBuilder out = new StringBuilder(input.length() + 16);
        // 当前已打开的标签，栈顶是最新打开的；结束时逆序闭合
        Deque<String> openTags = new ArrayDeque<>();
        int i = 0;
        int n = input.length();

        while (i < n) {
            char c = input.charAt(i);

            // 1) MiniMessage 标签：整个原样复制，不处理里面的 &
            if (c == '<') {
                int end = findTagEnd(input, i);
                if (end > 0) {
                    out.append(input, i, end + 1);
                    i = end + 1;
                    continue;
                }
            }

            // 2) 传统 & 编码
            if (c == '&' && i + 1 < n) {
                char code = Character.toLowerCase(input.charAt(i + 1));

                // &#RRGGBB 十六进制颜色
                if (code == '#' && i + 7 < n) {
                    String hex = input.substring(i + 2, i + 8);
                    if (hex.matches("[0-9a-fA-F]{6}")) {
                        closeAll(out, openTags);
                        out.append("<color:#").append(hex).append('>');
                        openTags.push("color");
                        i += 8;
                        continue;
                    }
                }

                // &r 重置
                if (code == 'r') {
                    closeAll(out, openTags);
                    i += 2;
                    continue;
                }

                // &a~&f、&0~&9 颜色码：先关掉全部旧标签（颜色码会清格式），再开新颜色
                String color = LEGACY_COLORS.get(code);
                if (color != null) {
                    closeAll(out, openTags);
                    out.append('<').append(color).append('>');
                    openTags.push(color);
                    i += 2;
                    continue;
                }

                // &l &o &n &m &k 格式码：可叠加，重复的不再开一次
                String format = LEGACY_FORMATS.get(code);
                if (format != null) {
                    if (!openTags.contains(format)) {
                        out.append('<').append(format).append('>');
                        openTags.push(format);
                    }
                    i += 2;
                    continue;
                }
            }

            // 3) 普通字符（包括不是合法编码的 &）
            out.append(c);
            i++;
        }

        closeAll(out, openTags);
        return out.toString();
    }

    /**
     * 找到从 start 位置开始的 MiniMessage 标签的结束位置 '&gt;'，找不到返回 -1。
     * 标签内部的引号字符串（例如 &lt;hover:show_text:'a &gt; b'&gt;）会被整体跳过。
     */
    private static int findTagEnd(String s, int start) {
        // 标签第一个字符必须是字母、'/' 或 '#'，否则把 '<' 当作普通字符（例如 "5 < 6"）
        if (start + 1 >= s.length()) {
            return -1;
        }
        char first = s.charAt(start + 1);
        if (!(Character.isLetter(first) || first == '/' || first == '#')) {
            return -1;
        }
        char quote = 0;
        for (int i = start + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
            } else if (c == '>') {
                return i;
            } else if (c == '<') {
                return -1; // 又遇到 '<'，说明前面的 '<' 不是标签
            }
        }
        return -1;
    }

    /** 逆序闭合所有已打开的标签。 */
    private static void closeAll(StringBuilder out, Deque<String> openTags) {
        while (!openTags.isEmpty()) {
            out.append("</").append(openTags.pop()).append('>');
        }
    }
}
