package com.example.enchantmentresistance.ritual;

import java.util.Random;

/**
 * 成功率计算。
 *
 * <p>基础值随村庄知识等级上涨：I 级 60%，每升一级 +7.5%，V 级 90%。
 *
 * <p>在此之上直接加减，**不封顶**：
 * <ul>
 *   <li>熟练度（重做）：每重做一次 +5%</li>
 *   <li>天气：亲和 +15%，畏惧 −10%</li>
 * </ul>
 *
 * <p>算出来 ≥100% 就必成；&lt;100% 就按那个数掷。所以堆到 105% 再遇畏惧 −10
 * 变成 95%，仍然会失败——这是有意的。
 */
public final class SuccessChance {

    /** 村庄知识 I 级时的基础成功率。 */
    public static final float BASE = 60f;

    /** 村庄每升一级的加成。 */
    public static final float PER_LEVEL = 7.5f;

    /** 每重做一次的熟练度加成。 */
    public static final float PER_REDO = 5f;

    /** 天气亲和 / 畏惧。 */
    public static final float WEATHER_AFFINITY = 15f;
    public static final float WEATHER_FEAR = -10f;

    private SuccessChance() {
    }

    /** 天气状态。 */
    public enum Weather {
        NEUTRAL(0f),
        AFFINITY(WEATHER_AFFINITY),
        FEAR(WEATHER_FEAR);

        private final float delta;

        Weather(float delta) {
            this.delta = delta;
        }

        public float delta() {
            return delta;
        }
    }

    /** 基础成功率：村庄知识等级 1–5。 */
    public static float base(int villageLevel) {
        int clamped = Math.max(1, Math.min(5, villageLevel));
        return BASE + PER_LEVEL * (clamped - 1);
    }

    /** 熟练度加成：重做次数 × 5%。 */
    public static float redoBonus(int redoCount) {
        return PER_REDO * Math.max(0, redoCount);
    }

    /** 最终成功率（百分比，可能 &gt; 100）。 */
    public static float total(int villageLevel, int redoCount, Weather weather) {
        return base(villageLevel) + redoBonus(redoCount) + weather.delta();
    }

    /** 最终成功率：天气影响直接给一个百分点。 */
    public static float total(int villageLevel, int redoCount, float weatherDelta) {
        return base(villageLevel) + redoBonus(redoCount) + weatherDelta;
    }

    /** 用仪式的天气关系算最终成功率。 */
    public static float total(int villageLevel, int redoCount, WeatherAffinity weather, WeatherType current) {
        return total(villageLevel, redoCount, weather.deltaFor(current));
    }

    /** 掷一次；≥100% 必成。 */
    public static boolean roll(Random random, float chancePercent) {
        if (chancePercent >= 100f) {
            return true;
        }
        if (chancePercent <= 0f) {
            return false;
        }
        return random.nextFloat() * 100f < chancePercent;
    }
}
