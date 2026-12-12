package com.example.enchantmentresistance.wild;

import com.example.enchantmentresistance.item.KnowledgeBookItem;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import com.example.enchantmentresistance.item.KnowledgeData;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;

import java.util.List;

/**
 * 打野掉落的智识之书：决定具体是哪本、变体、错误知识。
 *
 * <p>规则（工作台概率总区）：
 * <ul>
 *   <li>结构产出的书 12.5% 变体（海洋/森林/寒冬）；下界/末地的书只有通用结构出的
 *       才 3.125% 变体成异界，下界/末地结构自己不出异界</li>
 *   <li>18.75% 带错误知识，等级 1–4 均匀</li>
 * </ul>
 */
public final class WildKnowledgeFunction implements LootItemFunction {

    public static final MapCodec<WildKnowledgeFunction> CODEC = MapCodec.unit(
            new WildKnowledgeFunction(false));

    private static final List<String> COMMON_POOL = List.of(
            "ocean", "forest", "winter", "desert", "badlands", "nether", "end",
            "cave", "swamp");

    private final boolean common;

    public WildKnowledgeFunction(boolean common) {
        this.common = common;
    }

    @Override
    public ItemStack apply(ItemStack stack, LootContext context) {
        RandomSource random = context.getRandom();
        Item base = stack.getItem();
        if (this.common) {
            Item candidate = KnowledgeBooks.get(COMMON_POOL.get(random.nextInt(COMMON_POOL.size())));
            if (candidate != null) {
                base = candidate;
            }
        }
        String key = KnowledgeBooks.keyOf(new ItemStack(base));
        Item result = base;
        if (key != null) {
            String variant = variantOf(key, random);
            if (variant != null) {
                Item variantItem = KnowledgeBooks.get(variant);
                if (variantItem != null) {
                    result = variantItem;
                }
            }
        }
        ItemStack out = new ItemStack(result);
        KnowledgeData data = KnowledgeData.CLEAN;
        if (random.nextFloat() < 0.1875F) {
            data = data.withError(1 + random.nextInt(4));
        }
        KnowledgeBookItem.setData(out, data);
        return out;
    }

    /** 变体规则：海洋 12.5% 深海、森林 12.5% 丛林、寒冬 12.5% 极寒；下界/末地只有通用结构 3.125% 异界。 */
    private String variantOf(String key, RandomSource random) {
        float roll = random.nextFloat();
        return switch (key) {
            case "ocean" -> roll < 0.125F ? "deepsea" : null;
            case "forest" -> roll < 0.125F ? "jungle" : null;
            case "winter" -> roll < 0.125F ? "extremecold" : null;
            case "nether", "end" -> this.common && roll < 0.03125F ? "otherworld" : null;
            default -> null;
        };
    }

    @Override
    public MapCodec<? extends LootItemFunction> codec() {
        return CODEC;
    }
}
