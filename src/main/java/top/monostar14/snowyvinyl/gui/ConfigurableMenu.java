package top.monostar14.snowyvinyl.gui;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import top.monostar14.snowyvinyl.SnowyVinyl;
import top.monostar14.snowyvinyl.service.PreferenceService;
import top.monostar14.snowyvinyl.util.ItemStacks;
import top.monostar14.snowyvinyl.util.Messages;

/**
 * 通用可配置菜单：按 {@link GuiDefinition} 把 layout 渲染成箱子界面。
 *
 * <p>所有玩家看到的物品（材质、名字、描述、光泽、点击动作）都来自 gui/&lt;id&gt;.yml，
 * 代码里不再写死任何一格；点击时由 {@link top.monostar14.snowyvinyl.listener.GuiListener}
 * 读取 {@link #actionsAt(int)} 并执行。
 *
 * <p>占位符：
 * <ul>
 *   <li>&lt;player&gt; —— 打开菜单的玩家名；</li>
 *   <li>&lt;state&gt; —— 仅对带 toggle:xxx 动作的物品有效，按偏好当前值取 states.xxx.on / off。</li>
 * </ul>
 *
 * <p>开关状态变了以后调用 {@link #render()} 重新渲染：材质、名字、描述、光泽都会按新状态重建。
 */
public final class ConfigurableMenu implements InventoryHolder {

    private final SnowyVinyl plugin;
    private final GuiDefinition definition;
    private final Player viewer;
    private final Inventory inventory;

    /** 槽位 -> 该格物品的点击动作列表。 */
    private final Map<Integer, List<String>> slotActions = new HashMap<>();

    public ConfigurableMenu(SnowyVinyl plugin, GuiDefinition definition, Player viewer) {
        this.plugin = plugin;
        this.definition = definition;
        this.viewer = viewer;
        this.inventory = Bukkit.createInventory(this, definition.rows() * 9,
                Messages.parse(definition.title(), Messages.p("player", viewer.getName())));
        render();
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    /** 打开菜单给玩家。 */
    public void open(Player player) {
        player.openInventory(inventory);
    }

    /** 点击某个槽位时要执行的动作列表（副本，空列表表示这一格没有动作）。 */
    public List<String> actionsAt(int rawSlot) {
        return slotActions.getOrDefault(rawSlot, List.of());
    }

    /** 定义对象（监听器需要读 states 之类的信息时使用）。 */
    public GuiDefinition definition() {
        return definition;
    }

    /** 按配置重新渲染整个界面（切换开关后调用）。 */
    public void render() {
        inventory.clear();
        slotActions.clear();

        List<String> layout = definition.layout();
        for (int row = 0; row < layout.size(); row++) {
            String line = layout.get(row);
            for (int col = 0; col < 9; col++) {
                char key = line.charAt(col);
                if (key == ' ') {
                    continue;
                }
                GuiItemDefinition item = definition.items().get(key);
                if (item == null) {
                    continue; // 加载配置时已校验过，这里只是防御
                }
                int slot = row * 9 + col;
                inventory.setItem(slot, buildItem(item));
                if (!item.actions().isEmpty()) {
                    slotActions.put(slot, item.actions());
                }
            }
        }
    }

    /** 根据物品定义 + 当前开关状态生成实际物品。 */
    private ItemStack buildItem(GuiItemDefinition item) {
        // 组装占位符（值已经是 Component）：玩家名按纯文本插入，保证玩家输入安全
        Map<String, Component> placeholders = new HashMap<>();
        placeholders.put("player", Component.text(viewer.getName()));

        String toggleKey = item.toggleKey();
        boolean on = true;
        if (toggleKey != null) {
            on = isStateOn(toggleKey);
            GuiDefinition.StateTexts texts = definition.states().get(toggleKey);
            if (texts != null) {
                // 重要：states.on/off 是配置里的带颜色文本（MiniMessage 或 & 编码），
                // 必须先用 Messages.parse 解析成 Component 再作为"已解析占位符"插入；
                // 如果按字面文本插入，玩家看到的就是 <green>开启</green> 原样标签。
                placeholders.put("state", Messages.parse(on ? texts.on() : texts.off()));
            }
        }

        // 关闭状态可以使用 material-off / glow-off 换一套外观
        Material material = (!on && item.materialOff() != null) ? item.materialOff() : item.material();
        boolean glow = (!on && item.glowOff() != null) ? item.glowOff() : item.glow();

        Component name = resolve(item.name(), placeholders);
        List<Component> lore = item.lore().stream().map(line -> resolve(line, placeholders)).toList();
        return ItemStacks.create(material, name, lore, glow);
    }

    /** 某个开关 key 当前是否处于"开启"。目前只支持 stop-background-music。 */
    private boolean isStateOn(String stateKey) {
        if (stateKey.equalsIgnoreCase("stop-background-music")) {
            return plugin.getPreferences().stopBackgroundMusic(viewer);
        }
        plugin.getLogger().warning("GUI " + definition.id() + " 里出现了未知的开关 key: " + stateKey);
        return false;
    }

    /**
     * 把 raw 文本里的占位符替换成值后解析成 Component。
     *
     * <p>值已经是 Component，用 {@link Placeholder#component} 插入：
     * 配置文本里的颜色（&amp; 编码或 MiniMessage）都会生效，而占位符内容不会再被二次解析。
     */
    private static Component resolve(String raw, Map<String, Component> placeholders) {
        TagResolver[] resolvers = placeholders.entrySet().stream()
                .map(e -> Placeholder.component(e.getKey(), e.getValue()))
                .toArray(TagResolver[]::new);
        return Messages.parse(raw, resolvers);
    }
}
