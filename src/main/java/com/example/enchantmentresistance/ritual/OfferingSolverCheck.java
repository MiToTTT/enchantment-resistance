package com.example.enchantmentresistance.ritual;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * OfferingSolver 的自检程序。
 *
 * <p>不依赖 Minecraft，也不依赖测试框架，直接用 java 跑：
 * <pre>
 *   java com.example.enchantmentresistance.ritual.OfferingSolverCheck
 * </pre>
 */
public final class OfferingSolverCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("权重相同的两种材料必有解", OfferingSolverCheck::sameWeight);
        check("大权重材料（下界之星）单件就够", OfferingSolverCheck::heavyMaterial);
        check("所有解都落在容差内且每个至少 1 个", OfferingSolverCheck::withinTolerance);
        check("均匀随机不是永远同一个解", OfferingSolverCheck::notAlwaysSame);
        check("无解时返回 null", OfferingSolverCheck::noSolution);
        check("大权重材料放不进小需求", OfferingSolverCheck::heavyCannotFit);
        check("回退规则：±10% 失败时放宽到 ±20%", OfferingSolverCheck::fallback);
        check("数量不超过堆叠上限", OfferingSolverCheck::stackLimit);
        check("堆叠上限低的材料不会超标（鸡蛋 16）", OfferingSolverCheck::eggLimit);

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

    private static void sameWeight() {
        List<int[]> solutions = OfferingSolver.solutions(new int[]{1, 2}, 30, 3);
        require(!solutions.isEmpty(), "应当有解");
    }

    private static void heavyMaterial() {
        List<int[]> solutions = OfferingSolver.solutions(
                new int[]{180, 5}, new int[]{64, 64}, 200, 3);
        require(!solutions.isEmpty(), "应当有解");
    }

    private static void withinTolerance() {
        int[] weights = {2, 5, 7};
        int[] caps = {64, 64, 64};
        int target = 40;
        int tol = Math.max(3, Math.round(target * 0.10f));
        List<int[]> solutions = OfferingSolver.solutions(weights, caps, target, tol);
        require(!solutions.isEmpty(), "应当有解");
        for (int[] counts : solutions) {
            int sum = 0;
            for (int i = 0; i < weights.length; i++) {
                require(counts[i] >= 1, "每种材料至少 1 个");
                sum += counts[i] * weights[i];
            }
            require(Math.abs(sum - target) <= tol,
                    "总和 " + sum + " 超出容差 " + tol);
        }
    }

    private static void notAlwaysSame() {
        Random random = new Random(42);
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            OfferingSolver.Offering offering =
                    OfferingSolver.roll(random, new int[]{1, 2, 3}, new int[]{64, 64, 64}, 30, 3);
            require(offering != null, "应当有解");
            seen.add(java.util.Arrays.toString(offering.counts()));
        }
        require(seen.size() > 1, "200 次都抽到同一个解，随机失效了");
    }

    private static void noSolution() {
        OfferingSolver.Offering offering =
                OfferingSolver.roll(new Random(1), new int[]{100}, new int[]{1}, 10, 1);
        require(offering == null, "大权重凑小需求应当无解");
    }

    private static void heavyCannotFit() {
        List<int[]> solutions = OfferingSolver.solutions(
                new int[]{120, 3}, new int[]{1, 64}, 70, 7);
        require(solutions.isEmpty(), "120 一个就超了，应当无解");
    }

    private static void fallback() {
        Random random = new Random(7);
        OfferingSolver.Offering offering =
                OfferingSolver.rollWithFallback(random, new int[]{11}, new int[]{64}, 40);
        require(offering != null, "回退后应当有解");
        require(Math.abs(offering.total() - 40) <= 8, "回退后仍超出 20%");
    }

    private static void stackLimit() {
        int[] weights = {1};
        int[] caps = {5};
        List<int[]> solutions = OfferingSolver.solutions(weights, caps, 30, 0);
        require(solutions.isEmpty(), "上限 5 个凑不出 30，应当无解");
        List<int[]> ok = OfferingSolver.solutions(weights, caps, 5, 0);
        require(ok.size() == 1 && ok.get(0)[0] == 5, "上限 5 个刚好凑 5");
    }

    private static void eggLimit() {
        // 鸡蛋权重 1、堆叠 16：需求 100 点不可能用一个堆 16 个鸡蛋凑出来
        List<int[]> solutions = OfferingSolver.solutions(
                new int[]{1, 9}, new int[]{16, 64}, 100, 1);
        for (int[] counts : solutions) {
            require(counts[0] <= 16, "鸡蛋不能超过 16 个，实际 " + counts[0]);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
