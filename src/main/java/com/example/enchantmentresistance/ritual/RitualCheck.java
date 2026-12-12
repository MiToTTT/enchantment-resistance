package com.example.enchantmentresistance.ritual;

import java.util.Random;

/**
 * 八档仪式的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.RitualCheck
 * </pre>
 */
public final class RitualCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("八档的权重与占比", RitualCheck::weightsAndShares);
        check("每级占比合计 100%", RitualCheck::sharesSumTo100);
        check("III 级材料固定 3 种", RitualCheck::tier3Kinds);
        check("I / II 级材料 2–3 种", RitualCheck::tier12Kinds);
        check("专属池按等级取", RitualCheck::poolByTier);
        check("附魔金苹果：颗数 1–5、权重 = 颗数×40", RitualCheck::goldenApple);
        check("书类：刚需 1 本书，权重等于档位", RitualCheck::bookEssentials);
        check("附魔档的原版上限分类", RitualCheck::productCategories);
        check("每场仪式都收 档位权重÷10 颗绿宝石", RitualCheck::emeraldFee);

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

    private static void weightsAndShares() {
        require(RitualType.TIER1_MAIN.weight() == 20 && RitualType.TIER1_MAIN.sharePercent() == 80, "I 主体");
        require(RitualType.TIER1_RARE.weight() == 30 && RitualType.TIER1_RARE.sharePercent() == 20, "I 小概率");
        require(RitualType.TIER2_MAIN.weight() == 60 && RitualType.TIER2_MAIN.sharePercent() == 80, "II 主体");
        require(RitualType.TIER2_RARE.weight() == 80 && RitualType.TIER2_RARE.sharePercent() == 20, "II 小概率");
        require(RitualType.TIER3_GUARANTEED.weight() == 120 && RitualType.TIER3_GUARANTEED.sharePercent() == 25, "III 保底");
        require(RitualType.TIER3_COMMON.weight() == 150 && RitualType.TIER3_COMMON.sharePercent() == 25, "III 一般");
        require(RitualType.TIER3_RARE.weight() == 180 && RitualType.TIER3_RARE.sharePercent() == 25, "III 稀有");
        require(RitualType.TIER3_LEGENDARY.weight() == 200 && RitualType.TIER3_LEGENDARY.sharePercent() == 25, "III 最稀有");
    }

    private static void sharesSumTo100() {
        for (int tier = 1; tier <= 3; tier++) {
            int sum = 0;
            for (RitualType type : RitualType.values()) {
                if (type.tier() == tier) {
                    sum += type.sharePercent();
                }
            }
            require(sum == 100, tier + " 级占比合计 " + sum + "%");
        }
    }

    private static void tier3Kinds() {
        Random random = new Random(11);
        for (RitualType type : RitualType.values()) {
            if (type.tier() != 3) {
                continue;
            }
            for (int i = 0; i < 50; i++) {
                RitualDefinition def = RitualFactory.roll(random, type);
                require(def.materialKinds() == 3, "III 级应为 3 种，实际 " + def.materialKinds());
            }
        }
    }

    private static void tier12Kinds() {
        Random random = new Random(12);
        boolean sawTwo = false;
        boolean sawThree = false;
        for (RitualType type : RitualType.values()) {
            if (type.tier() == 3) {
                continue;
            }
            for (int i = 0; i < 50; i++) {
                int kinds = RitualFactory.roll(random, type).materialKinds();
                require(kinds == 2 || kinds == 3, "材料种类越界：" + kinds);
                sawTwo |= kinds == 2;
                sawThree |= kinds == 3;
            }
        }
        require(sawTwo && sawThree, "2 种和 3 种都该出现过");
    }

    private static void poolByTier() {
        Random random = new Random(13);
        for (RitualType type : RitualType.values()) {
            RitualDefinition def = RitualFactory.roll(random, type);
            String expected = type.tier() >= 3 ? "III" : type.tier() == 2 ? "II" : "I";
            require(!def.specificPool().isEmpty(), expected + " 池不该是空的");
            for (RitualMaterials.Entry entry : def.specificPool()) {
                require(expected.equals(entry.pool()),
                        "池子串味：" + entry.itemId() + " 属于 " + entry.pool());
            }
        }
    }

    private static void goldenApple() {
        Random random = new Random(14);
        for (int i = 0; i < 200; i++) {
            RitualDefinition def = RitualFactory.roll(random, RitualType.TIER3_RARE);
            if (def.product().kind() != ProductKind.GOLDEN_APPLE) {
                continue;
            }
            int count = def.essentials().get(0).count();
            require(count >= 1 && count <= 5, "颗数越界：" + count);
            require(def.requiredWeight() == count * 40, "权重应为颗数×40");
        }
    }

    private static void bookEssentials() {
        Random random = new Random(15);
        for (RitualType type : RitualType.values()) {
            for (int i = 0; i < 30; i++) {
                RitualDefinition def = RitualFactory.roll(random, type);
                if (def.product().kind() == ProductKind.GOLDEN_APPLE) {
                    continue;
                }
                RitualDefinition.Required required = def.essentials().get(0);
                require("book".equals(required.itemId()), "书类刚需应为书");
                require(required.count() == 1, "书 1 本");
                require(def.requiredWeight() == type.weight(), "书类权重应等于档位");
            }
        }
    }

    private static void productCategories() {
        require(RitualType.TIER2_MAIN.products()[0].minVanilla() == 4, "II 主体要排除上限 III 的附魔");
        require(RitualType.TIER2_RARE.products()[1].maxVanilla() == 3, "II 小概率的上限 III 档");
        for (RitualType type : RitualType.values()) {
            for (RitualType.ProductOption product : type.products()) {
                if (product.kind() != ProductKind.ENCHANTED_BOOK || !product.hasLevels()) {
                    continue;
                }
                boolean shouldBreak = product.label().startsWith("gui.enchantment_resistance.ritual.breakthrough_");
                require(product.breakthrough() == shouldBreak,
                        product.label() + " 的突破标记不对");
                if (product.label().equals("gui.enchantment_resistance.ritual.tier_5")) {
                    require(product.minVanilla() == 5, "V 级档只该出上限 V 的附魔");
                }
            }
        }
    }

    private static void emeraldFee() {
        Random random = new Random(1);
        for (RitualType type : RitualType.values()) {
            RitualDefinition def = RitualFactory.roll(random, type);
            require(def.essentials().stream().anyMatch(required ->
                            "minecraft:emerald".equals(required.itemId()) && required.count() == Math.max(1, type.weight() / 10)),
                    type + " 的绿宝石数量不对");
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private RitualCheck() {
    }
}
