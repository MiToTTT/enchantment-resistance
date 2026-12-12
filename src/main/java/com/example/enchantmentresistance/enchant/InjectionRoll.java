package com.example.enchantmentresistance.enchant;

import com.example.enchantmentresistance.item.KnowledgeBookLines;
import com.example.enchantmentresistance.item.KnowledgeData;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * 《地质学进阶》注入一次的结算规则。
 *
 * <ol>
 *   <li>书上有错误知识 → 全部清零；</li>
 *   <li>否则随机 +1 或突破；随机到的一边满了（+1 全占 / 突破已满）就转另一边；</li>
 *   <li>突破一本最多一条：没有就随机书线里一条有等级的附魔给原版上限 +2；
 *       已有但没满就升到最高；已有且已满就不再加第二条。</li>
 * </ol>
 */
public final class InjectionRoll {

    private InjectionRoll() {
    }

    public static KnowledgeData apply(String bookKey, KnowledgeData data,
                                      ToIntFunction<String> vanillaMax, RandomSource random) {
        if (data.errorLevel() > 0) {
            return data.withError(0);
        }
        List<String> line = KnowledgeBookLines.of(bookKey);
        if (line.isEmpty()) {
            return data;
        }
        boolean plusFirst = random.nextBoolean();
        KnowledgeData result = plusFirst
                ? tryBoost(line, data, random)
                : tryBreakthrough(line, data, vanillaMax, random);
        if (result != data) {
            return result;
        }
        return plusFirst
                ? tryBreakthrough(line, data, vanillaMax, random)
                : tryBoost(line, data, random);
    }

    /** 随机给书线里一条还没有 +1 的附魔 +1；全占则原样返回。 */
    private static KnowledgeData tryBoost(List<String> line, KnowledgeData data, RandomSource random) {
        List<String> available = new ArrayList<>();
        for (String id : line) {
            if (!data.boosts().contains(id)) {
                available.add(id);
            }
        }
        if (available.isEmpty()) {
            return data;
        }
        List<String> boosts = new ArrayList<>(data.boosts());
        boosts.add(available.get(random.nextInt(available.size())));
        return data.withBoosts(List.copyOf(boosts));
    }

    /**
     * 突破：已有未满的升到最高；没有突破就随机书线里一条有等级的附魔给 +2；
     * 已有但已满则原样返回（一本最多一条）。
     */
    private static KnowledgeData tryBreakthrough(List<String> line, KnowledgeData data,
                                                 ToIntFunction<String> vanillaMax, RandomSource random) {
        List<KnowledgeData.Breakthrough> existing = data.breakthroughs();
        for (int i = 0; i < existing.size(); i++) {
            KnowledgeData.Breakthrough b = existing.get(i);
            int top = vanillaMax.applyAsInt(b.enchantment()) + 2;
            if (b.maxLevel() < top) {
                List<KnowledgeData.Breakthrough> list = new ArrayList<>(existing);
                list.set(i, new KnowledgeData.Breakthrough(b.enchantment(), top));
                return data.withBreakthroughs(List.copyOf(list));
            }
        }
        if (!existing.isEmpty()) {
            return data;
        }
        List<String> candidates = new ArrayList<>();
        for (String id : line) {
            if (vanillaMax.applyAsInt(id) > 1) {
                candidates.add(id);
            }
        }
        if (candidates.isEmpty()) {
            return data;
        }
        String id = candidates.get(random.nextInt(candidates.size()));
        List<KnowledgeData.Breakthrough> list = new ArrayList<>(data.breakthroughs());
        list.add(new KnowledgeData.Breakthrough(id, vanillaMax.applyAsInt(id) + 2));
        return data.withBreakthroughs(List.copyOf(list));
    }
}
