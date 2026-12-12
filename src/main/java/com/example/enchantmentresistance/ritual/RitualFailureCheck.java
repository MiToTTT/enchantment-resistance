package com.example.enchantmentresistance.ritual;

import java.util.Random;

/**
 * 失败产出的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.RitualFailureCheck
 * </pre>
 */
public final class RitualFailureCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("四种结果都出现，且比例接近 50/25/15/10", RitualFailureCheck::distribution);
        check("空气什么都不给", RitualFailureCheck::nothingIsEmpty);
        check("金苹果仪式偏差出普通苹果", RitualFailureCheck::deviationForApple);
        check("书类仪式偏差出附魔书", RitualFailureCheck::deviationForBook);
        check("诅咒书给附魔书，诅咒物品给装备", RitualFailureCheck::cursedKinds);
        check("诅咒物品的装备来自候选表且不重复遗漏", RitualFailureCheck::equipmentPool);
        check("失败台词按产出分", RitualFailureCheck::villagerLines);

        System.out.println();
        if (failures == 0) {
            System.out.println("全部通过");
        } else {
            System.out.println(failures + " 项失败");
            System.exit(1);
        }
    }

    private static void check(String name, Runnable body) {
        try {
            body.run();
            System.out.println("[ok] " + name);
        } catch (AssertionError error) {
            failures++;
            System.out.println("[FAIL] " + name + " — " + error.getMessage());
        }
    }

    private static void distribution() {
        Random random = new Random(2026);
        int[] counts = new int[RitualFailure.Kind.values().length];
        int n = 200_000;
        RitualType.ProductOption book = RitualType.ProductOption.enchant("V", 5, 5);
        for (int i = 0; i < n; i++) {
            counts[RitualFailure.roll(random, book).kind().ordinal()]++;
        }
        int nothing = counts[RitualFailure.Kind.NOTHING.ordinal()];
        int deviation = counts[RitualFailure.Kind.DEVIATION.ordinal()];
        int cursedBook = counts[RitualFailure.Kind.CURSED_BOOK.ordinal()];
        int cursedItem = counts[RitualFailure.Kind.CURSED_ITEM.ordinal()];

        require(ratio(nothing, n, 0.50f), "空气比例偏离：" + nothing);
        require(ratio(deviation, n, 0.25f), "偏差比例偏离：" + deviation);
        require(ratio(cursedBook, n, 0.15f), "诅咒书比例偏离：" + cursedBook);
        require(ratio(cursedItem, n, 0.10f), "诅咒物品比例偏离：" + cursedItem);
    }

    private static void nothingIsEmpty() {
        Random random = new Random(7);
        RitualType.ProductOption book = RitualType.ProductOption.enchant("V", 5, 5);
        boolean sawNothing = false;
        for (int i = 0; i < 2000; i++) {
            RitualFailure.Result result = RitualFailure.roll(random, book);
            if (result.kind() == RitualFailure.Kind.NOTHING) {
                sawNothing = true;
                require(result.isEmpty(), "空气不该带物品");
            }
        }
        require(sawNothing, "2000 次里应当出现空气");
    }

    private static void deviationForApple() {
        Random random = new Random(8);
        RitualType.ProductOption apple = RitualType.ProductOption.goldenApple();
        int seen = 0;
        for (int i = 0; i < 5000 && seen < 20; i++) {
            RitualFailure.Result result = RitualFailure.roll(random, apple);
            if (result.kind() != RitualFailure.Kind.DEVIATION) {
                continue;
            }
            seen++;
            require(result.items().size() == 1, "偏差只给一件");
            require("apple".equals(result.items().get(0).itemId()),
                    "金苹果仪式偏差应出普通苹果，实际 " + result.items().get(0).itemId());
        }
        require(seen == 20, "没能收集到足够样本");
    }

    private static void deviationForBook() {
        Random random = new Random(9);
        RitualType.ProductOption book = RitualType.ProductOption.enchant("III–IV", 3, 4);
        int seen = 0;
        for (int i = 0; i < 5000 && seen < 20; i++) {
            RitualFailure.Result result = RitualFailure.roll(random, book);
            if (result.kind() != RitualFailure.Kind.DEVIATION) {
                continue;
            }
            seen++;
            require("enchanted_book".equals(result.items().get(0).itemId()), "书类偏差应出附魔书");
        }
        require(seen == 20, "没能收集到足够样本");
    }

    private static void cursedKinds() {
        Random random = new Random(10);
        RitualType.ProductOption book = RitualType.ProductOption.enchant("V", 5, 5);
        int books = 0;
        int items = 0;
        for (int i = 0; i < 20000; i++) {
            RitualFailure.Result result = RitualFailure.roll(random, book);
            if (result.kind() == RitualFailure.Kind.CURSED_BOOK) {
                books++;
                require("enchanted_book".equals(result.items().get(0).itemId()), "诅咒书应是附魔书");
            } else if (result.kind() == RitualFailure.Kind.CURSED_ITEM) {
                items++;
                require(!"enchanted_book".equals(result.items().get(0).itemId()), "诅咒物品应是装备");
            }
        }
        require(books > 1000 && items > 500, "两类诅咒都应常见：" + books + "/" + items);
    }

    private static void equipmentPool() {
        Random random = new Random(11);
        RitualType.ProductOption book = RitualType.ProductOption.enchant("V", 5, 5);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < 20000; i++) {
            RitualFailure.Result result = RitualFailure.roll(random, book);
            if (result.kind() == RitualFailure.Kind.CURSED_ITEM) {
                seen.add(result.items().get(0).itemId());
            }
        }
        require(seen.size() >= 30, "候选装备表应被充分抽到，实际只出现 " + seen.size() + " 种");
    }

    private static boolean ratio(int count, int total, float expected) {
        float actual = (float) count / total;
        return Math.abs(actual - expected) < 0.01f;
    }

    private static void villagerLines() {
        for (RitualFailure.Kind kind : RitualFailure.Kind.values()) {
            String line = RitualFailure.villagerLine(kind);
            require(!line.isEmpty(), kind + " 没有台词");
            require(line.startsWith("gui.enchantment_resistance.ritual.failure."), kind + " 台词前缀不统一");
        }
        require(!RitualFailure.villagerLine(RitualFailure.Kind.NOTHING)
                        .equals(RitualFailure.villagerLine(RitualFailure.Kind.DEVIATION)),
                "空气与偏差台词应不同");
    }
    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private RitualFailureCheck() {
    }
}
