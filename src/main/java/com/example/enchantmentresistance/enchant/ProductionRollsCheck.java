package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.item.KnowledgeData;
import net.minecraft.util.RandomSource;

/**
 * 制书概率的自检，不依赖游戏。
 */
public final class ProductionRollsCheck {

    private ProductionRollsCheck() {
    }

    public static void main(String[] args) {
        RandomSource random = RandomSource.create(20260101L);
        int samples = 200000;

        int deepsea = 0;
        int jungle = 0;
        int extremecold = 0;
        for (int i = 0; i < samples; i++) {
            deepsea += "deepsea".equals(ProductionRolls.variantKey("ocean", random)) ? 1 : 0;
            jungle += "jungle".equals(ProductionRolls.variantKey("forest", random)) ? 1 : 0;
            extremecold += "extremecold".equals(ProductionRolls.variantKey("winter", random)) ? 1 : 0;
        }
        near("深海之书", deepsea / (double) samples, 0.05, 0.005);
        near("丛林之书", jungle / (double) samples, 0.025, 0.004);
        near("极寒之书", extremecold / (double) samples, 0.025, 0.004);

        // 错误率 0 永远 0 级
        for (int i = 0; i < 1000; i++) {
            if (ProductionRolls.errorLevel(0, random) != 0) {
                throw new AssertionError("错误率 0 却出了错误知识");
            }
        }
        // 错误率 96：4 条判定，期望 4 × 9/16 = 2.25
        long total = 0;
        int max = 0;
        int runs = 100000;
        for (int i = 0; i < runs; i++) {
            int level = ProductionRolls.errorLevel(96, random);
            total += level;
            max = Math.max(max, level);
        }
        near("96% 错误率平均级数", total / (double) runs, 2.25, 0.05);
        if (max > 4) {
            throw new AssertionError("错误知识级数超过 4");
        }
        // 错误率 24：1 条判定，出 1 级的概率 9/16
        int one = 0;
        for (int i = 0; i < runs; i++) {
            one += ProductionRolls.errorLevel(24, random) == 1 ? 1 : 0;
        }
        near("24% 错误率一级概率", one / (double) runs, 9.0 / 16.0, 0.01);

        // 错误率 > 24 不该再好词条
        KnowledgeData noGood = ProductionRolls.goodWords("ocean", 48,
                KnowledgeData.CLEAN, id -> 5, random);
        if (!noGood.equals(KnowledgeData.CLEAN)) {
            throw new AssertionError("错误率超过 24% 还出了好词条");
        }
        int boostHits = 0;
        int boostSlots = 0;
        int breakthroughs = 0;
        java.util.Set<Integer> breakthroughCaps = new java.util.HashSet<>();
        java.util.List<String> oceanLine =
                com.example.enchantmentresistance.item.KnowledgeBookLines.of("ocean");
        for (int i = 0; i < runs; i++) {
            KnowledgeData data = ProductionRolls.goodWords("ocean", 0,
                    KnowledgeData.CLEAN, id -> 5, random);
            boostHits += data.boosts().size();
            boostSlots += oceanLine.size();
            if (data.boosts().size() > data.boosts().stream().distinct().count()) {
                throw new AssertionError("同一本书出现了重复的 +1 附魔");
            }
            if (!data.breakthroughs().isEmpty()) {
                breakthroughs++;
                for (KnowledgeData.Breakthrough breakthrough : data.breakthroughs()) {
                    int cap = breakthrough.maxLevel();
                    if (cap < 6 || cap > 7) {
                        throw new AssertionError("突破上限应为原版 +1/+2，实际 " + cap);
                    }
                    breakthroughCaps.add(cap);
                }
            }
        }
        near("每种附魔 +1 概率", boostHits / (double) boostSlots, 0.12, 0.01);
        near("突破概率", breakthroughs / (double) runs, 0.05, 0.01);
        if (breakthroughCaps.size() < 2) {
            throw new AssertionError("突破上限没有随机（只出现 " + breakthroughCaps + "）");
        }

        // 变体书：至少一条 +1（100%），突破 75%
        int variantBoostEmpty = 0;
        int variantBreakthroughs = 0;
        java.util.List<String> deepseaLine =
                com.example.enchantmentresistance.item.KnowledgeBookLines.of("deepsea");
        if (deepseaLine.isEmpty()) {
            throw new AssertionError("深海线为空");
        }
        for (int i = 0; i < runs; i++) {
            KnowledgeData data = ProductionRolls.goodWords("deepsea", 0,
                    KnowledgeData.CLEAN, id -> 5, random);
            if (data.boosts().isEmpty()) {
                variantBoostEmpty++;
            }
            if (!data.breakthroughs().isEmpty()) {
                variantBreakthroughs++;
            }
        }
        if (variantBoostEmpty != 0) {
            throw new AssertionError("变体书还有 " + variantBoostEmpty + " 本没有 +1");
        }
        near("变体书突破概率", variantBreakthroughs / (double) runs, 0.75, 0.02);

        System.out.println("制书概率：全部通过");
    }

    private static void near(String name, double actual, double expected, double tolerance) {
        if (Math.abs(actual - expected) > tolerance) {
            throw new AssertionError(name + "：期望 " + expected + "，实际 " + actual);
        }
        System.out.printf("%s：%.4f（期望 %.3f）%n", name, actual, expected);
    }
}
