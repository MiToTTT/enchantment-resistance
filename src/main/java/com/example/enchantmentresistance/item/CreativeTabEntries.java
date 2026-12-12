package com.example.enchantmentresistance.item;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 把智识之书塞进原版的「工具与实用物品」页。
 *
 * <p>不自己开一栏：26.2 的创造模式页签是按 column 绝对定位的，原版上下两排
 * 各七栏已经排满，多出来的页签没地方放。塞进现成的一栏最稳。
 *
 * <p>创造栏里每本书给两本：一本原始（干净），一本带满级「错误知识！！！！」——
 * 后者用来直接看/测错误知识的显示。
 */
public final class CreativeTabEntries {

    private static final ResourceKey<CreativeModeTab> TOOLS_AND_UTILITIES =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB,
                    Identifier.withDefaultNamespace("tools_and_utilities"));

    private CreativeTabEntries() {
    }

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(TOOLS_AND_UTILITIES).register(output -> {
            for (Item item : KnowledgeBooks.all()) {
                output.accept(new ItemStack(item));

                ItemStack cursed = new ItemStack(item);
                KnowledgeBookItem.setData(cursed, KnowledgeData.CLEAN.withError(4));
                output.accept(cursed);
            }
            output.accept(com.example.enchantmentresistance.block.KnowledgeBookshelfBlock.stack());
            EnchantmentResistance.LOGGER.info("enchantment_resistance: added knowledge books to tools_and_utilities");
        });
    }
}
