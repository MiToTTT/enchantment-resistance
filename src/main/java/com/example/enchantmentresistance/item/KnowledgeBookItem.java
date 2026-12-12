package com.example.enchantmentresistance.item;

import com.example.enchantmentresistance.enchant.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * 智识之书。
 *
 * <p>名字之外，简介里写明这本书收的是哪条附魔线，以及书上的词条：
 * 「错误知识！」（红色，感叹号数量 = 等级）、「某附魔 等级 +1」、「突破：某附魔」。
 */
public class KnowledgeBookItem extends Item {

    private final String key;

    public KnowledgeBookItem(String key, Item.Properties properties) {
        super(properties);
        this.key = key;
    }

    /** 这本书对应的工作台条目，比如 {@code ocean}。 */
    public String key() {
        return this.key;
    }

    /** 读书上的词条；没有就是干净的书。 */
    public static KnowledgeData dataOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return KnowledgeData.CLEAN;
        }
        return stack.getOrDefault(ModComponents.KNOWLEDGE_DATA, KnowledgeData.CLEAN);
    }

    /** 写词条；干净的数据就把组件去掉。 */
    public static void setData(ItemStack stack, KnowledgeData data) {
        if (data.equals(KnowledgeData.CLEAN)) {
            stack.remove(ModComponents.KNOWLEDGE_DATA);
        } else {
            stack.set(ModComponents.KNOWLEDGE_DATA, data);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("item.enchantment_resistance.knowledge_book_" + this.key + ".desc")
                .withStyle(ChatFormatting.GRAY));

        KnowledgeData data = dataOf(stack);
        if (data.errorLevel() > 0) {
            tooltip.accept(Component.translatable("item.enchantment_resistance.knowledge_book.error_knowledge").append("！".repeat(data.errorLevel()))
                    .withStyle(ChatFormatting.RED));
        }
        for (String id : data.boosts()) {
            tooltip.accept(Component.translatable("item.enchantment_resistance.knowledge_book.boost",
                    Transcendence.name(context, id)).withStyle(ChatFormatting.GRAY));
        }
        for (KnowledgeData.Breakthrough breakthrough : data.breakthroughs()) {
            tooltip.accept(Component.translatable("item.enchantment_resistance.knowledge_book.breakthrough",
                            Transcendence.name(context, breakthrough.enchantment()).getString())
                    .withStyle(ChatFormatting.BLUE));
        }
    }
}
