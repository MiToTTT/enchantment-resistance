package com.example.enchantmentresistance.item;

import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 「超越！」属性：物品上的一条记录，每种附魔最多一条。
 *
 * <p>只有带着它，物品才能持有高于 V 的该附魔。挂在物品上后由物品提示自动显示。
 */
public record Transcendence(List<String> enchantments) implements TooltipProvider {

    public static final Codec<Transcendence> CODEC = Codec.STRING.listOf()
            .xmap(Transcendence::new, Transcendence::enchantments);

    public static final Transcendence EMPTY = new Transcendence(List.of());

    /** 加上一条，已经有的不重复。 */
    public Transcendence plus(String enchantment) {
        if (this.enchantments.contains(enchantment)) {
            return this;
        }
        List<String> next = new ArrayList<>(this.enchantments);
        next.add(enchantment);
        return new Transcendence(List.copyOf(next));
    }

    @Override
    public void addToTooltip(Item.TooltipContext context, Consumer<Component> tooltip,
                             TooltipFlag flag, net.minecraft.core.component.DataComponentGetter getter) {
        for (String id : this.enchantments) {
            tooltip.accept(Component.translatable("tooltip.enchantment_resistance.transcendence", name(context, id))
                    .withStyle(ChatFormatting.BLUE));
        }
    }

    static Component name(Item.TooltipContext context, String id) {
        Identifier identifier = Identifier.tryParse(id);
        if (identifier == null) {
            return Component.literal(id);
        }
        Holder<Enchantment> holder = context.registries()
                .lookupOrThrow(Registries.ENCHANTMENT)
                .get(ResourceKey.create(Registries.ENCHANTMENT, identifier))
                .orElse(null);
        return holder == null ? Component.literal(id) : holder.value().description();
    }
}
