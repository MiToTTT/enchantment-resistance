package com.example.enchantmentresistance.ritual;

import java.util.List;
import java.util.Random;

/**
 * 仪式失败的产出。
 *
 * <p>占比：空气 50% / 偏差 25% / 诅咒书 15% / 诅咒物品 10%。材料不返还。
 *
 * <p>「偏差」按产物不同分成两支：
 * <ul>
 *   <li>书类仪式：出附魔书，等级照旧、种类随机</li>
 *   <li>附魔金苹果仪式：出普通苹果</li>
 * </ul>
 */
public final class RitualFailure {

    public enum Kind {
        /** 什么都没有。 */
        NOTHING,
        /** 出了东西，但不是单子上那件。 */
        DEVIATION,
        /** 带绑定或消失诅咒的附魔书。 */
        CURSED_BOOK,
        /** 带诅咒的随机装备。 */
        CURSED_ITEM
    }

    /** 一次失败的产出：哪些物品、各几个。 */
    public record Result(Kind kind, List<Item> items) {
        public boolean isEmpty() {
            return items.isEmpty();
        }
    }

    public record Item(String itemId, int count) {
    }

    private static final int NOTHING_WEIGHT = 50;
    private static final int DEVIATION_WEIGHT = 25;
    private static final int CURSED_BOOK_WEIGHT = 15;
    private static final int CURSED_ITEM_WEIGHT = 10;
    private static final int TOTAL = NOTHING_WEIGHT + DEVIATION_WEIGHT
            + CURSED_BOOK_WEIGHT + CURSED_ITEM_WEIGHT;

    /** 诅咒物品的候选装备。全随机，不按等级分档。 */
    private static final String[] EQUIPMENT = {
            "wooden_sword", "stone_sword", "iron_sword", "golden_sword", "diamond_sword",
            "wooden_axe", "stone_axe", "iron_axe", "golden_axe", "diamond_axe",
            "wooden_pickaxe", "stone_pickaxe", "iron_pickaxe", "golden_pickaxe", "diamond_pickaxe",
            "leather_helmet", "chainmail_helmet", "iron_helmet", "golden_helmet", "diamond_helmet",
            "leather_chestplate", "chainmail_chestplate", "iron_chestplate", "golden_chestplate", "diamond_chestplate",
            "leather_leggings", "chainmail_leggings", "iron_leggings", "golden_leggings", "diamond_leggings",
            "leather_boots", "chainmail_boots", "iron_boots", "golden_boots", "diamond_boots",
    };

    private RitualFailure() {
    }

    /** 失败后村民在玩家回到村子时说的话；按产出分三种。 */
    public static String villagerLine(Kind kind) {
        return switch (kind) {
            case NOTHING -> "gui.enchantment_resistance.ritual.failure.nothing";
            case DEVIATION -> "gui.enchantment_resistance.ritual.failure.deviation";
            case CURSED_BOOK, CURSED_ITEM ->
                    "gui.enchantment_resistance.ritual.failure.cursed";
        };
    }

    /** 掷一次失败产出。 */
    public static Result roll(Random random, RitualType.ProductOption product) {
        int roll = random.nextInt(TOTAL);
        if (roll < NOTHING_WEIGHT) {
            return new Result(Kind.NOTHING, List.of());
        }
        roll -= NOTHING_WEIGHT;

        if (roll < DEVIATION_WEIGHT) {
            return deviation(random, product);
        }
        roll -= DEVIATION_WEIGHT;

        if (roll < CURSED_BOOK_WEIGHT) {
            return new Result(Kind.CURSED_BOOK, List.of(new Item("enchanted_book", 1)));
        }

        return new Result(Kind.CURSED_ITEM,
                List.of(new Item(EQUIPMENT[random.nextInt(EQUIPMENT.length)], 1)));
    }

    private static Result deviation(Random random, RitualType.ProductOption product) {
        if (product.kind() == ProductKind.GOLDEN_APPLE) {
            return new Result(Kind.DEVIATION, List.of(new Item("apple", 1)));
        }
        // 书类：等级照旧、种类随机（种类由上层按等级重新抽，这里只给“书”）
        return new Result(Kind.DEVIATION, List.of(new Item("enchanted_book", 1)));
    }
}
