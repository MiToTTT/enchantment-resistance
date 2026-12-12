package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 祭品数量求解器。
 *
 * <p>规则：先定下 2–3 种材料（每种只有一个权重值），再求一组整数数量，使
 * {@code x·w₁ + y·w₂ + z·w₃} 落进「需求总权重 ±容差」的区间。
 *
 * <p><b>每种材料的数量不能超过它自己的堆叠上限</b>——不是人为设的阈值，
 * 而是一组物品最多就装那么多（鸡蛋 16、末影珍珠 16、不死图腾 1、其余大多 64）。
 *
 * <p>所有可行解一起收集，然后均匀随机取一个——不是取第一个凑出来的解。
 */
public final class OfferingSolver {

    /** 解太多时截断，避免调用方传进 6 种材料把内存吃穿。截断后仍是均匀抽样，只是样本集变小。 */
    public static final int MAX_SOLUTIONS = 20000;

    /** 一次求解的结果：与 weights 一一对应的数量。 */
    public record Offering(int[] counts, int total) {
    }

    private OfferingSolver() {
    }

    /** 不带堆叠上限的版本：每种材料的自然上限是「容差上限 / 权重」。 */
    public static List<int[]> solutions(int[] weights, int target, int tolerance) {
        int[] caps = new int[weights.length];
        for (int i = 0; i < weights.length; i++) {
            caps[i] = Integer.MAX_VALUE;
        }
        return solutions(weights, caps, target, tolerance);
    }

    /**
     * 收集全部可行解。
     *
     * @param weights  每种材料的权重（都 ≥ 1）
     * @param maxCounts 每种材料的数量上限（堆叠上限）
     * @param target   需求总权重
     * @param tolerance 允许的偏差（正数）
     */
    public static List<int[]> solutions(int[] weights, int[] maxCounts, int target, int tolerance) {
        List<int[]> found = new ArrayList<>();
        if (weights == null || weights.length == 0 || target <= 0) {
            return found;
        }
        int low = Math.max(weights.length, target - tolerance);
        int high = target + tolerance;
        int[] counts = new int[weights.length];
        search(weights, maxCounts, counts, 0, 0, low, high, found);
        return found;
    }

    private static void search(int[] weights, int[] maxCounts, int[] counts, int index,
                               int sum, int low, int high, List<int[]> found) {
        if (found.size() >= MAX_SOLUTIONS) {
            return;
        }
        if (index == weights.length) {
            if (sum >= low && sum <= high) {
                found.add(counts.clone());
            }
            return;
        }

        int weight = weights[index];
        int natural = Math.max(1, high / Math.max(1, weight));
        int cap = Math.min(maxCounts[index], natural);
        for (int count = 1; count <= cap; count++) {
            int next = sum + weight * count;
            if (next > high) {
                break;
            }
            counts[index] = count;
            search(weights, maxCounts, counts, index + 1, next, low, high, found);
        }
        counts[index] = 0;
    }

    /** 均匀随机取一个可行解，没有可行解返回 null。 */
    public static Offering roll(Random random, int[] weights, int[] maxCounts, int target, int tolerance) {
        List<int[]> found = solutions(weights, maxCounts, target, tolerance);
        if (found.isEmpty()) {
            return null;
        }
        int[] counts = found.get(random.nextInt(found.size()));
        int total = 0;
        for (int i = 0; i < counts.length; i++) {
            total += counts[i] * weights[i];
        }
        return new Offering(counts, total);
    }

    /** 按策划的容差规则求解：先试 ±10%（至少 ±3 点），不行再放到 ±20%。 */
    public static Offering rollWithFallback(Random random, int[] weights, int[] maxCounts, int target) {
        int primary = Math.max(3, Math.round(target * 0.10f));
        Offering offering = roll(random, weights, maxCounts, target, primary);
        if (offering != null) {
            return offering;
        }
        int fallback = Math.max(primary, Math.round(target * 0.20f));
        return roll(random, weights, maxCounts, target, fallback);
    }
}
