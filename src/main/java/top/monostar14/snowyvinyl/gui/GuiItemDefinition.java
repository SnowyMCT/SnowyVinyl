package top.monostar14.snowyvinyl.gui;

import java.util.List;
import org.bukkit.Material;

/**
 * 一个 GUI 物品的配置（只保存"配置里的原始值"，渲染时再解析占位符）。
 *
 * <p>对应 gui/&lt;菜单&gt;.yml 里 items 下的一个条目：
 * <pre>
 * S:
 *   material: JUKEBOX
 *   material-off: NOTE_BLOCK   # 仅开关类物品需要：关闭状态时换材质
 *   name: "&lt;yellow&gt;播放唱片时停止背景音乐&lt;/yellow&gt;"
 *   lore:
 *     - "&lt;gray&gt;当前状态：&lt;/gray&gt;&lt;state&gt;"
 *   glow: true
 *   glow-off: false            # 关闭状态时是否发光
 *   actions:                   # 点击后依次执行的动作
 *     - "toggle:stop-background-music"
 * </pre>
 *
 * @param material    物品材质（开启状态 / 普通物品）
 * @param materialOff 关闭状态使用的材质，可为 null（表示不切换）
 * @param name        显示名（MiniMessage 原始文本，可含占位符）
 * @param lore        描述（MiniMessage 原始文本列表，可含占位符）
 * @param glow        是否发光（开启状态 / 普通物品）
 * @param glowOff     关闭状态是否发光，可为 null（表示沿用 glow）
 * @param actions     点击动作列表，格式为 "类型:参数"
 */
public record GuiItemDefinition(
        Material material,
        Material materialOff,
        String name,
        List<String> lore,
        boolean glow,
        Boolean glowOff,
        List<String> actions) {

    /** 第一个 toggle 动作的状态 key（例如 "stop-background-music"）；不是开关物品时返回 null。 */
    public String toggleKey() {
        for (String action : actions) {
            if (action.toLowerCase(java.util.Locale.ROOT).startsWith("toggle:")) {
                return action.substring("toggle:".length());
            }
        }
        return null;
    }
}
