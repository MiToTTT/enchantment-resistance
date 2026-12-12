package com.example.enchantmentresistance.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * 《地质学进阶》：不是智识之书，只是制书时由《地质学基础》以 10% 概率变体出来的
 * 独立物品，用来在制书页给智识之书做注入强化。
 */
public class GeologyAdvancedItem extends Item {

    /** 金色物品名。 */
    private static final int GOLD = 0xFFAA00;

    public GeologyAdvancedItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(Style.EMPTY.withColor(GOLD));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.enchantment_resistance.geology_advanced.desc")
                .withStyle(ChatFormatting.GRAY));
    }
}
