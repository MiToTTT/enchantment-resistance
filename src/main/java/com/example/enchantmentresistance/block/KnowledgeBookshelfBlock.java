package com.example.enchantmentresistance.block;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * 智识书架：直接套用原版书架的外观（模型/贴图都指向 {@code minecraft:block/bookshelf}），
 * 所以玩家换材质包时它会跟着变。
 *
 * <p>功能上它同时算原版书架（已加进 {@code minecraft:enchantment_power_provider} 标签），
 * 并额外按数量提升附魔等阶：每 5 个 +1 阶，0–4 I、5–9 II、10+ III。
 */
public final class KnowledgeBookshelfBlock extends Block {

    public static final String ID = "knowledge_bookshelf";

    private static Block registered;

    private KnowledgeBookshelfBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** 注册方块与物品；在模组初始化时调用一次。 */
    public static Block register() {
        Identifier id = EnchantmentResistance.id(ID);
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);

        Block block = Registry.register(
                BuiltInRegistries.BLOCK,
                blockKey,
                new KnowledgeBookshelfBlock(BlockBehaviour.Properties.of()
                        .setId(blockKey)
                        .mapColor(MapColor.WOOD)
                        .strength(1.5F)
                        .sound(SoundType.WOOD)
                        .ignitedByLava()));
        Registry.register(
                BuiltInRegistries.ITEM,
                itemKey,
                new BlockItem(block, new Item.Properties().setId(itemKey)));
        registered = block;
        return block;
    }

    /** 注册后的方块实例（测试/数据用）。 */
    public static Block block() {
        return registered;
    }

    /** 智识书架的物品。 */
    public static Item item() {
        return BuiltInRegistries.ITEM.get(EnchantmentResistance.id(ID)).map(ref -> ref.value())
                .orElse(net.minecraft.world.item.Items.AIR);
    }

    public static ItemStack stack() {
        return new ItemStack(item());
    }
}
