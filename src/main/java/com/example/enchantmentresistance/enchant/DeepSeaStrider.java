package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * 深海驾驭者的互斥处理：它是深海探索者的全面升级替代，二者不能共存。
 *
 * <p>规则：只要物品上有深海驾驭者，深海探索者一律被剥掉（无论等级高低）；
 * 反过来，深海探索者永远不能覆盖深海驾驭者。
 */
public final class DeepSeaStrider {

    public static final Identifier DEEP_SEA_STRIDER_ID = EnchantmentResistance.id("deep_sea_strider");
    public static final Identifier DEPTH_STRIDER_ID =
            Identifier.fromNamespaceAndPath("minecraft", "depth_strider");

    private DeepSeaStrider() {
    }

    /** 物品上的深海驾驭者等级；没有就是 0。 */
    public static int deepSeaStriderLevel(ItemStack stack) {
        ItemEnchantments enchantments = stack.getOrDefault(
                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            var key = holder.unwrapKey().orElse(null);
            if (key != null && key.identifier().equals(DEEP_SEA_STRIDER_ID)) {
                return enchantments.getLevel(holder);
            }
        }
        return 0;
    }

    /** 物品（含成书的存储附魔）上有没有深海探索者。 */
    public static boolean hasDepthStrider(ItemStack stack) {
        return depthStriderLevel(stack) > 0;
    }

    /** 深海探索者等级（读普通附魔与成书的存储附魔）。 */
    public static int depthStriderLevel(ItemStack stack) {
        for (ItemEnchantments enchantments : enchantmentsOf(stack)) {
            for (Holder<Enchantment> holder : enchantments.keySet()) {
                var key = holder.unwrapKey().orElse(null);
                if (key != null && key.identifier().equals(DEPTH_STRIDER_ID)) {
                    return enchantments.getLevel(holder);
                }
            }
        }
        return 0;
    }

    /** 物品（含成书的存储附魔）上有没有深海驾驭者。 */
    public static boolean hasDeepSeaStrider(ItemStack stack) {
        return deepSeaStriderLevel(stack) > 0;
    }

    /** 除了深海探索者之外还有没有别的附魔。 */
    public static boolean hasOtherEnchantments(ItemStack stack) {
        for (ItemEnchantments enchantments : enchantmentsOf(stack)) {
            for (Holder<Enchantment> holder : enchantments.keySet()) {
                var key = holder.unwrapKey().orElse(null);
                if (key != null && !key.identifier().equals(DEPTH_STRIDER_ID)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 普通附魔 + 存储附魔。 */
    public static java.util.List<ItemEnchantments> enchantmentsOf(ItemStack stack) {
        java.util.List<ItemEnchantments> result = new java.util.ArrayList<>(2);
        ItemEnchantments normal = stack.getOrDefault(
                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (!normal.isEmpty()) {
            result.add(normal);
        }
        ItemEnchantments stored = stack.getOrDefault(
                DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (!stored.isEmpty()) {
            result.add(stored);
        }
        return result;
    }

    /** 同时存在时剥掉深海探索者，保留深海驾驭者。 */
    public static void stripDepthStrider(ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemEnchantments enchantments = stack.getOrDefault(
                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        if (enchantments.isEmpty()) {
            return;
        }
        boolean rider = false;
        Holder<Enchantment> strider = null;
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            var key = holder.unwrapKey().orElse(null);
            if (key == null) {
                continue;
            }
            if (key.identifier().equals(DEEP_SEA_STRIDER_ID)) {
                rider = true;
            } else if (key.identifier().equals(DEPTH_STRIDER_ID)) {
                strider = holder;
            }
        }
        if (rider && strider != null) {
            ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(enchantments);
            Holder<Enchantment> remove = strider;
            mutable.removeIf(holder -> holder.equals(remove));
            stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
        }
    }
}
