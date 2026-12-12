package com.example.enchantmentresistance.enchant;

import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;

import java.util.Map;
import java.util.function.Consumer;

/**
 * 装备上的突破许可：某附魔最高能到几级。
 *
 * <p>提示里只显示「突破」两个字，不暴露具体上限——设计台 m04：不显示突破所至的等级。
 * 具体数字由铁砧与附魔台自己用 {@link LimitBreaks} 读。
 */
public record LimitBreak(Map<String, Integer> caps) implements TooltipProvider {

    public static final LimitBreak EMPTY = new LimitBreak(Map.of());

    /** 序列化格式与旧的裸 map 一致，老存档读得回来。 */
    public static final Codec<LimitBreak> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
            .xmap(LimitBreak::new, LimitBreak::caps);

    public LimitBreak {
        caps = Map.copyOf(caps);
    }

    @Override
    public void addToTooltip(Item.TooltipContext context, Consumer<Component> tooltip,
                             TooltipFlag flag, DataComponentGetter getter) {
        if (!caps.isEmpty()) {
            tooltip.accept(Component.translatable("tooltip.enchantment_resistance.break")
                    .withStyle(ChatFormatting.BLUE));
        }
    }
}
