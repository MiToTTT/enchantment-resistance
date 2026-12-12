package com.example.enchantmentresistance.ritual;

import java.util.List;
import java.util.Random;

/**
 * 天气关系的自检。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.WeatherCheck
 * </pre>
 */
public final class WeatherCheck {

    private static int failures = 0;

    public static void main(String[] args) {
        check("无降水群系：晴 / 雷暴", WeatherCheck::dryBiome);
        check("温暖有降水：晴 / 雨 / 雷暴", WeatherCheck::warmBiome);
        check("寒冷有降水：晴 / 雪 / 雷暴", WeatherCheck::coldBiome);
        check("亲和与畏惧独立出现，且同时存在时不同", WeatherCheck::independentPresenceAndDistinct);
        check("亲和 +15、畏惧 −10、其他 0", WeatherCheck::deltas);
        check("下界末地：没有天气因素", WeatherCheck::noWeather);
        check("成功率里扣天气：105 遇畏惧变 95", WeatherCheck::chanceWithWeather);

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

    private static void dryBiome() {
        List<WeatherType> list = WeatherAffinity.candidates(false, false);
        require(list.size() == 2, "应有两种天气");
        require(list.contains(WeatherType.CLEAR) && list.contains(WeatherType.THUNDER), "应是晴与雷暴");
        require(!list.contains(WeatherType.RAIN) && !list.contains(WeatherType.SNOW), "不该有降水");
    }

    private static void warmBiome() {
        List<WeatherType> list = WeatherAffinity.candidates(true, false);
        require(list.size() == 3, "应三种天气");
        require(list.contains(WeatherType.RAIN), "应有降雨");
        require(!list.contains(WeatherType.SNOW), "温暖群系不该下雪");
    }

    private static void coldBiome() {
        List<WeatherType> list = WeatherAffinity.candidates(true, true);
        require(list.size() == 3, "应三种天气");
        require(list.contains(WeatherType.SNOW), "寒冷群系应有降雪");
        require(!list.contains(WeatherType.RAIN), "寒冷群系不该有降雨");
    }

    private static void independentPresenceAndDistinct() {
        Random random = new Random(2026);
        int affinityPresent = 0;
        int fearPresent = 0;
        int bothPresent = 0;
        int neitherPresent = 0;
        for (int i = 0; i < 5000; i++) {
            WeatherAffinity w = WeatherAffinity.roll(random, true, false);
            if (w.affinity() != null) {
                affinityPresent++;
            }
            if (w.fear() != null) {
                fearPresent++;
            }
            if (w.affinity() != null && w.fear() != null) {
                bothPresent++;
                require(w.affinity() != w.fear(), "亲和与畏惧撞了：" + w.affinity());
            }
            if (w.affinity() == null && w.fear() == null) {
                neitherPresent++;
            }
        }
        // 独立 50% 抛硬币：单项出现率约 50%，两者同时 / 均不出现约 25%
        require(affinityPresent >= 2200 && affinityPresent <= 2800,
                "亲和出现率应接近 50%，实际 " + affinityPresent / 50.0 + "%");
        require(fearPresent >= 2200 && fearPresent <= 2800,
                "畏惧出现率应接近 50%，实际 " + fearPresent / 50.0 + "%");
        require(bothPresent >= 1000 && bothPresent <= 1500,
                "两者同时出现应接近 25%，实际 " + bothPresent / 50.0 + "%");
        require(neitherPresent >= 1000 && neitherPresent <= 1500,
                "两者都不出现应接近 25%，实际 " + neitherPresent / 50.0 + "%");
    }

    private static void deltas() {
        WeatherAffinity w = new WeatherAffinity(WeatherType.RAIN, WeatherType.THUNDER);
        require(Math.abs(w.deltaFor(WeatherType.RAIN) - 15f) < 0.01f, "亲和应 +15");
        require(Math.abs(w.deltaFor(WeatherType.THUNDER) + 10f) < 0.01f, "畏惧应 −10");
        require(Math.abs(w.deltaFor(WeatherType.CLEAR)) < 0.01f, "其他天气 0");
    }

    private static void noWeather() {
        WeatherAffinity none = WeatherAffinity.none();
        require(!none.hasWeatherFactor(), "不该有天气因素");
        require(Math.abs(none.deltaFor(WeatherType.THUNDER)) < 0.01f, "永远 0");
    }

    private static void chanceWithWeather() {
        WeatherAffinity w = new WeatherAffinity(WeatherType.CLEAR, WeatherType.THUNDER);
        // V 级 90 + 重做 3 次(15) = 105，遇畏惧雷暴 −10 → 95
        float chance = SuccessChance.total(5, 3, w, WeatherType.THUNDER);
        require(Math.abs(chance - 95f) < 0.01f, "应是 95，实际 " + chance);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private WeatherCheck() {
    }
}
