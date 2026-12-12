package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 祭品构建器：抽材料、分配份额、解数量、必要时重抽。
 *
 * <p>规则来自企划与后续讨论：
 * <ul>
 *   <li>祭品 = 1 种通用材料 + 1–2 种专属材料</li>
 *   <li>通用材料占需求总权重的 <b>5%–25%（随机）</b>，剩下的交给专属材料</li>
 *   <li>整份祭品的总和要落在需求 ±10%（至少 ±3 点），不行放宽 ±20%</li>
 *   <li>每种材料的数量不超过它自己的堆叠上限</li>
 *   <li>仍凑不出就重抽材料</li>
 * </ul>
 */
public final class OfferingBuilder {

    /** 通用材料占总权重的比例区间。 */
    private static final float GENERIC_SHARE_MIN = 0.05f;
    private static final float GENERIC_SHARE_MAX = 0.25f;

    /** 重抽材料的次数上限。 */
    private static final int RETRIES = 12;

    private OfferingBuilder() {
    }

    /** 选中的一种材料加上它的数量。 */
    public record Picked(RitualMaterials.Entry entry, int count) {
        public int weightTotal() {
            return entry.weight() * count;
        }
    }

    /** 一次完整的祭品方案。 */
    public record Offering(List<Picked> materials, int total, int target, float genericShare) {
    }

    public static Offering build(Random random, int target) {
        return build(random, target, RitualMaterials.GENERIC, RitualMaterials.SPECIFIC, 2);
    }

    /**
     * @param materialKinds 材料一共几种（2 或 3）：1 种通用 + 其余专属
     */
    public static Offering build(Random random, int target,
                                 List<RitualMaterials.Entry> genericPool,
                                 List<RitualMaterials.Entry> specificPool,
                                 int materialKinds) {
        int specificCount = Math.max(1, materialKinds - 1);
        int primary = Math.max(3, Math.round(target * 0.10f));
        int fallback = Math.max(primary, Math.round(target * 0.20f));

        List<RitualMaterials.Entry> generics = affordable(genericPool, target + fallback);
        List<RitualMaterials.Entry> specifics = affordable(specificPool, target + fallback);
        if (generics.isEmpty() || specifics.isEmpty()) {
            return null;
        }

        for (int attempt = 0; attempt < RETRIES; attempt++) {
            int tolerance = attempt < RETRIES / 2 ? primary : fallback;

            RitualMaterials.Entry generic = generics.get(random.nextInt(generics.size()));
            List<RitualMaterials.Entry> picked = new ArrayList<>();
            picked.add(generic);
            picked.addAll(pickDistinct(random, specifics, specificCount));
            if (picked.size() < materialKinds) {
                continue;
            }

            // 1) 通用材料占随机份额，四舍五入到整件
            float share = GENERIC_SHARE_MIN + random.nextFloat() * (GENERIC_SHARE_MAX - GENERIC_SHARE_MIN);
            int genericTarget = Math.round(target * share);
            int genericCount = Math.max(1, Math.round((float) genericTarget / generic.weight()));
            genericCount = Math.min(genericCount, generic.stackSize());
            int genericTotal = genericCount * generic.weight();

            // 2) 剩下的交给专属材料
            int remaining = target - genericTotal;
            int[] weights = new int[picked.size() - 1];
            int[] caps = new int[weights.length];
            for (int i = 1; i < picked.size(); i++) {
                weights[i - 1] = picked.get(i).weight();
                caps[i - 1] = picked.get(i).stackSize();
            }
            OfferingSolver.Offering solved =
                    OfferingSolver.roll(random, weights, caps, remaining, tolerance);
            if (solved == null) {
                continue;
            }

            List<Picked> materials = new ArrayList<>();
            materials.add(new Picked(generic, genericCount));
            for (int i = 0; i < weights.length; i++) {
                materials.add(new Picked(picked.get(i + 1), solved.counts()[i]));
            }

            int total = genericTotal + solved.total();
            if (Math.abs(total - target) > tolerance) {
                continue;
            }
            return new Offering(materials, total, target, (float) genericTotal / total);
        }
        return null;
    }

    /** 单件权重就超过上限的材料没有意义，先踢掉。 */
    private static List<RitualMaterials.Entry> affordable(List<RitualMaterials.Entry> pool, int maxWeight) {
        List<RitualMaterials.Entry> result = new ArrayList<>();
        for (RitualMaterials.Entry entry : pool) {
            if (entry.weight() > 0 && entry.weight() <= maxWeight) {
                result.add(entry);
            }
        }
        return result;
    }

    /** 按物品 id 去重：同一个池里可能留了两行同样的东西。 */
    private static List<RitualMaterials.Entry> pickDistinct(Random random,
                                                            List<RitualMaterials.Entry> pool,
                                                            int count) {
        List<RitualMaterials.Entry> copy = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (RitualMaterials.Entry entry : pool) {
            if (seen.add(entry.itemId())) {
                copy.add(entry);
            }
        }
        List<RitualMaterials.Entry> picked = new ArrayList<>();
        for (int i = 0; i < count && !copy.isEmpty(); i++) {
            picked.add(copy.remove(random.nextInt(copy.size())));
        }
        return picked;
    }
}
