package top.monostar14.snowyvinyl.util;

import java.util.List;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * 物品构建工具：把"材质 + 名字 + 描述 + 是否发光"打包成一个 {@link ItemStack}。
 *
 * <p>要点：
 * <ul>
 *   <li>Paper 26.x 的物品名 API 是 {@code meta.customName()/itemName()}，
 *       老的 {@code setDisplayName(String)} 已废弃——我们用 Adventure 组件直接设置，不用再转换颜色代码；</li>
 *   <li>{@code itemName} 和 {@code customName} 的区别：itemName 不会被铁砧改、也不会默认斜体，
 *       做 GUI 物品更合适；</li>
 *   <li>{@code setEnchantmentGlintOverride(true)} 可以让物品带附魔光泽而不真的附魔。</li>
 * </ul>
 */
public final class ItemStacks {

    private ItemStacks() {
    }

    /**
     * 创建自定义物品。
     *
     * @param material 物品材质
     * @param name     显示名（Adventure 组件，可带颜色）
     * @param lore     描述行，传 {@code List.of()} 表示没有描述
     * @param glowing  是否带附魔光泽
     */
    public static ItemStack create(Material material, Component name, List<Component> lore, boolean glowing) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            // 极少数材质（例如 AIR）没有 ItemMeta，直接返回原物品，避免 NPE
            return item;
        }
        meta.itemName(name);
        meta.lore(lore);
        // 隐藏物品自带的属性文字（例如工具的攻击力），让自定义描述看起来更干净。
        // 注意：26.x 里 HIDE_ADDITIONAL_TOOLTIP 等 ItemFlag 已被标记为废弃，
        // 想精细控制 tooltip 要用数据组件（DataComponentTypes），这里就不演示了。
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        if (glowing) {
            meta.setEnchantmentGlintOverride(true);
        }
        item.setItemMeta(meta);
        return item;
    }

    /** 创建 GUI 填充物：名字为空格的染色玻璃板，用来画边框。 */
    public static ItemStack filler(Material material) {
        // Component.space() 是"看不见的名字"；如果用空字符串某些版本会显示默认物品名
        return create(material, Component.space(), List.of(), false);
    }
}
