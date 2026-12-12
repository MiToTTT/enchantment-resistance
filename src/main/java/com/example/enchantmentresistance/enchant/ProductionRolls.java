package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.item.KnowledgeBookLines;
import com.example.enchantmentresistance.item.KnowledgeData;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * 制书的概率部分，纯计算，方便自检。
 *
 * <p>数值都来自工作台概率总区：变体 5% / 2.5% / 2.5%；自产错误率每个异群系
 * 区块 +4%、上限 96%，每满 24% 一条判定字段、每条 9/16；好词条（等级+1 12%、
 * 突破上限 5%（随机 +1/+2），各自独立）要求错误率 ≤ 24%。变体书额外：至少一条 +1 100%，突破 75%。
 */
public final class ProductionRolls {

    private ProductionRolls() {
    }

    /** 生产变体：海洋 5% → 深海，森林 2.5% → 丛林，寒冬 2.5% → 极寒。 */
    /** 四本变体：深海 / 丛林 / 极寒 / 异界。 */
    public static boolean isVariant(String key) {
        return "deepsea".equals(key) || "jungle".equals(key)
                || "extremecold".equals(key) || "otherworld".equals(key);
    }

    public static String variantKey(String base, RandomSource random) {
        float roll = random.nextFloat();
        return switch (base) {
            case "ocean" -> roll < 0.05F ? "deepsea" : base;
            case "forest" -> roll < 0.025F ? "jungle" : base;
            case "winter" -> roll < 0.025F ? "extremecold" : base;
            case "cave" -> roll < 0.10F ? "geology_advanced" : base;
            default -> base;
        };
    }

    /** 错误率（0–96）→ 错误知识级数：每满 24 一条判定字段，最多 4 条，每条 9/16。 */
    public static int errorLevel(int rate, RandomSource random) {
        int fields = Math.min(4, rate / 24);
        int level = 0;
        for (int i = 0; i < fields; i++) {
            if (random.nextFloat() < 9.0F / 16.0F) {
                level++;
            }
        }
        return level;
    }

    /**
     * 好词条：错误率 ≤ 24% 时，等级+1（12%）与突破（5%）各自独立判定。
     *
     * @param vanillaMax 附魔的原版上限（拿不到就按 5 算）
     */
    public static KnowledgeData goodWords(String key, int errorRate, KnowledgeData data,
                                          ToIntFunction<String> vanillaMax, RandomSource random) {
        if (errorRate > 24) {
            return data;
        }
        List<String> line = KnowledgeBookLines.of(key);
        if (line.isEmpty()) {
            return data;
        }
        // 本书分管的每种附魔各自独立 12%，一本最多一条；无等级附魔（上限 1）没有 +1 这回事
        List<String> leveled = new java.util.ArrayList<>();
        for (String id : line) {
            if (vanillaMax.applyAsInt(id) > 1) {
                leveled.add(id);
            }
        }
        if (leveled.isEmpty()) {
            return data;
        }
        List<String> boosts = new java.util.ArrayList<>(data.boosts());
        for (String id : leveled) {
            if (!boosts.contains(id) && random.nextFloat() < 0.12F) {
                boosts.add(id);
            }
        }
        // 变体书：至少一条 +1 保底
        if (isVariant(key) && boosts.isEmpty()) {
            boosts.add(leveled.get(random.nextInt(leveled.size())));
        }
        if (!boosts.equals(data.boosts())) {
            data = data.withBoosts(List.copyOf(boosts));
        }
        // 变体书突破 75%，其余 5%
        float breakthroughChance = isVariant(key) ? 0.75F : 0.05F;
        if (random.nextFloat() < breakthroughChance) {
            String id = leveled.get(random.nextInt(leveled.size()));
            int max = vanillaMax.applyAsInt(id);
            data = data.withBreakthroughs(List.of(
                    new KnowledgeData.Breakthrough(id, max + 1 + random.nextInt(2))));
        }
        return data;
    }
}
