package com.example.enchantmentresistance.item;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * 《地质学进阶》的物品注册。它不在 {@link KnowledgeBooks} 里。
 */
public final class GeologyItems {

    private static final Identifier ID = EnchantmentResistance.id("geology_advanced");
    private static Item advanced;

    private GeologyItems() {
    }

    public static void register() {
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, ID);
        advanced = Registry.register(BuiltInRegistries.ITEM, ID,
                new GeologyAdvancedItem(new Item.Properties().setId(itemKey).stacksTo(1)));
    }

    public static Item advanced() {
        return advanced;
    }
}
