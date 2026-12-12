package com.example.enchantmentresistance.trade;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.MerchantOffers;

/**
 * 把村民/游商出售结果里的附魔剥掉。
 *
 * <p>装备、工具、钓竿、弓这些保留交易、只去附魔（白板照常卖）；
 * 附魔书本身就是附魔，没有“白板”版本，整条移除。
 */
public final class EnchantedTradeFilter {

    private EnchantedTradeFilter() {
    }

    public static void apply(MerchantOffers offers) {
        var iterator = offers.iterator();
        while (iterator.hasNext()) {
            var offer = iterator.next();
            ItemStack result = offer.getResult();
            if (result.is(Items.ENCHANTED_BOOK)) {
                iterator.remove();
                continue;
            }
            if (!result.getEnchantments().isEmpty()) {
                result.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            }
            result.remove(DataComponents.STORED_ENCHANTMENTS);
        }
    }
}
