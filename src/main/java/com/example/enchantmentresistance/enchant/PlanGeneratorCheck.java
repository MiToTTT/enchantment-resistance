package com.example.enchantmentresistance.enchant;

import net.minecraft.util.RandomSource;

/**
 * 附魔方案数值的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.enchant.PlanGeneratorCheck
 * </pre>
 */
public final class PlanGeneratorCheck {

    private static final RandomSource RANDOM = RandomSource.create(1234L);

    private static int failures = 0;

    public static void main(String[] args) {
        check("0 个书架不可附魔", () -> require(PlanGenerator.levelCap(0) == 0, "应为 0"));
        check("1–4 个书架上限 II", () -> {
            require(PlanGenerator.levelCap(1) == 2, "1 个应为 2");
            require(PlanGenerator.levelCap(4) == 2, "4 个应为 2");
        });
        check("5–8 个书架每 +0.5 向下取整", () -> {
            require(PlanGenerator.levelCap(5) == 2, "5 个应为 2");
            require(PlanGenerator.levelCap(6) == 3, "6 个应为 3");
            require(PlanGenerator.levelCap(7) == 3, "7 个应为 3");
            require(PlanGenerator.levelCap(8) == 4, "8 个应为 4");
        });
        check("9–15 个书架每 +1", () -> {
            require(PlanGenerator.levelCap(9) == 5, "9 个应为 5");
            require(PlanGenerator.levelCap(14) == 10, "14 个应为 10");
        });
        check("满 15 个再 +1", () -> require(PlanGenerator.levelCap(15) == 12, "15 个应为 12"));
        check("上限封顶 12", () -> {
            require(PlanGenerator.levelCap(15) == 12, "15 个应为 12");
            require(PlanGenerator.levelCap(30) == 12, "30 个也应为 12");
        });
        check("不突破时单附魔上限最多 IV", () -> {
            require(PlanGenerator.tableCap(5) == 4, "5 级上限应压到 4");
            require(PlanGenerator.tableCap(4) == 4, "4 级还是 4");
            require(PlanGenerator.tableCap(3) == 3, "3 级还是 3");
            require(PlanGenerator.tableCap(1) == 1, "无等级还是 1");
        });

        check("分配：每件至少 1 级", () -> {
            int[] levels = PlanGenerator.distribute(2, new int[]{2, 4}, RANDOM);
            require(levels[0] >= 1 && levels[1] >= 1, "每件至少 1");
            require(sum(levels) == 2, "总和应为 2，实际 " + sum(levels));
        });
        check("分配：总和正确", () -> {
            int[] levels = PlanGenerator.distribute(5, new int[]{5, 3}, RANDOM);
            require(sum(levels) == 5, "总和应为 5，实际 " + sum(levels));
            require(levels[0] <= 5 && levels[1] <= 3, "不能超上限");
        });
        check("分配：刚好填满", () -> {
            int[] levels = PlanGenerator.distribute(12, new int[]{5, 4, 3}, RANDOM);
            require(sum(levels) == 12, "总和应为 12");
            require(levels[0] == 5 && levels[1] == 4 && levels[2] == 3, "应全满");
        });
        check("分配：塞不下就停在满级", () -> {
            int[] levels = PlanGenerator.distribute(30, new int[]{5, 3}, RANDOM);
            require(sum(levels) == 8, "最多 5+3，实际 " + sum(levels));
        });
        check("升阶：只加不减", () -> {
            int[] before = {2, 1};
            int[] after = PlanGenerator.grow(before, new int[]{5, 3}, 1, RANDOM);
            require(after[0] >= before[0] && after[1] >= before[1], "不能有哪件变少");
            require(sum(after) == sum(before) + 1, "只该多 1 级");
        });
        check("分配有随机性（不会全堆一条）", () -> {
            boolean varied = false;
            for (int seed = 0; seed < 20 && !varied; seed++) {
                int[] levels = PlanGenerator.distribute(6, new int[]{5, 5}, RandomSource.create(seed));
                if (levels[0] != levels[1]) {
                    varied = true;
                }
            }
            require(varied, "20 个种子里两条等级全一样，分配没随机");
        });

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

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static int sum(int[] values) {
        int total = 0;
        for (int value : values) {
            total += value;
        }
        return total;
    }

    private PlanGeneratorCheck() {
    }
}
