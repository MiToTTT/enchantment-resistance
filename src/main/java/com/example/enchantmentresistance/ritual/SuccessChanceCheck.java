package com.example.enchantmentresistance.ritual;

import java.util.Random;

/**
 * 成功率规则的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.SuccessChanceCheck
 * </pre>
 */
public final class SuccessChanceCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("基础值：I 级 60，V 级 90", SuccessChanceCheck::baseCurve);
        check("越界的村庄等级会被夹住", SuccessChanceCheck::baseClamp);
        check("熟练度：每次重做 +5", SuccessChanceCheck::redoBonus);
        check("天气：亲和 +15、畏惧 −10", SuccessChanceCheck::weatherDelta);
        check("不封顶：105 遇畏惧变 95", SuccessChanceCheck::noCap);
        check("≥100% 必成", SuccessChanceCheck::guaranteed);
        check("95% 仍然会失败（不是必成）", SuccessChanceCheck::stillCanFail);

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

    private static void baseCurve() {
        require(Math.abs(SuccessChance.base(1) - 60f) < 0.01f, "I 级应为 60");
        require(Math.abs(SuccessChance.base(5) - 90f) < 0.01f, "V 级应为 90");
        require(Math.abs(SuccessChance.base(3) - 75f) < 0.01f, "III 级应为 75");
    }

    private static void baseClamp() {
        require(Math.abs(SuccessChance.base(0) - 60f) < 0.01f, "0 应夹到 I 级");
        require(Math.abs(SuccessChance.base(99) - 90f) < 0.01f, "99 应夹到 V 级");
    }

    private static void redoBonus() {
        require(Math.abs(SuccessChance.redoBonus(0)) < 0.01f, "没重做过没有加成");
        require(Math.abs(SuccessChance.redoBonus(4) - 20f) < 0.01f, "四次应是 +20");
        require(Math.abs(SuccessChance.redoBonus(-3)) < 0.01f, "负数当 0");
    }

    private static void weatherDelta() {
        require(Math.abs(SuccessChance.Weather.AFFINITY.delta() - 15f) < 0.01f, "亲和 +15");
        require(Math.abs(SuccessChance.Weather.FEAR.delta() + 10f) < 0.01f, "畏惧 −10");
        require(Math.abs(SuccessChance.Weather.NEUTRAL.delta()) < 0.01f, "无天气 0");
    }

    private static void noCap() {
        // V 级 90 + 重做 3 次(15) = 105，遇畏惧 −10 = 95
        float total = SuccessChance.total(5, 3, SuccessChance.Weather.FEAR);
        require(Math.abs(total - 95f) < 0.01f, "应是 95，实际 " + total);
        float affinity = SuccessChance.total(5, 3, SuccessChance.Weather.AFFINITY);
        require(Math.abs(affinity - 120f) < 0.01f, "应保留 120 而不是截断，实际 " + affinity);
    }

    private static void guaranteed() {
        Random random = new Random(1);
        for (int i = 0; i < 1000; i++) {
            require(SuccessChance.roll(random, 100f), "100% 应必成");
            require(SuccessChance.roll(random, 120f), "120% 应必成");
        }
    }

    private static void stillCanFail() {
        Random random = new Random(2);
        int fail = 0;
        for (int i = 0; i < 10000; i++) {
            if (!SuccessChance.roll(random, 95f)) {
                fail++;
            }
        }
        // 期望 5%，给宽松区间
        require(fail > 300 && fail < 700, "95% 的失败次数应在 3%–7% 之间，实际 " + fail);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private SuccessChanceCheck() {
    }
}
