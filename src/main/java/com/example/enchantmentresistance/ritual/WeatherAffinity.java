package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 一场仪式的天气关系。
 *
 * <p>亲和、畏惧各自独立 50%：可能只有亲和、只有畏惧、两者都有，也可能都没有。
 * 两者都有时候选天气互不相同。亲和天气 +15%，畏惧天气 −10%。
 *
 * <p>候选天气由村庄所在群系决定：
 * <ul>
 *   <li>无降水的群系：晴、雷暴</li>
 *   <li>有降水且寒冷：晴、降雪、雷暴</li>
 *   <li>有降水且温暖：晴、降雨、雷暴</li>
 * </ul>
 *
 * <p>下界与末地没有天气，这里的两个字段都为 null。
 */
public record WeatherAffinity(WeatherType affinity, WeatherType fear) {

    public WeatherAffinity {
        if (affinity != null && affinity == fear) {
            throw new IllegalArgumentException("亲和与畏惧不能是同一场天气：" + affinity);
        }
    }

    public boolean hasWeatherFactor() {
        return affinity != null || fear != null;
    }

    /**
     * 当前天气对成功率的影响（百分点）。
     */
    public float deltaFor(WeatherType current) {
        if (affinity != null && affinity == current) {
            return SuccessChance.WEATHER_AFFINITY;
        }
        if (fear != null && fear == current) {
            return SuccessChance.WEATHER_FEAR;
        }
        return 0f;
    }

    /** 该群系能出现的天气。 */
    public static List<WeatherType> candidates(boolean hasPrecipitation, boolean coldEnoughToSnow) {
        List<WeatherType> list = new ArrayList<>();
        list.add(WeatherType.CLEAR);
        if (hasPrecipitation) {
            list.add(coldEnoughToSnow ? WeatherType.SNOW : WeatherType.RAIN);
        }
        list.add(WeatherType.THUNDER);
        return list;
    }

    /** 按群系掷一份天气关系；没有天气的维度返回空关系。 */
    public static WeatherAffinity roll(Random random, boolean hasPrecipitation,
                                       boolean coldEnoughToSnow) {
        return roll(random, candidates(hasPrecipitation, coldEnoughToSnow));
    }

    /** 亲和、畏惧各自独立 50%；都可能没有，也允许同时出现（天气互不相同）。 */
    public static WeatherAffinity roll(Random random, List<WeatherType> candidates) {
        if (candidates == null || candidates.isEmpty()) {
            return new WeatherAffinity(null, null);
        }
        List<WeatherType> copy = new ArrayList<>(candidates);
        WeatherType affinity = random.nextBoolean() && !copy.isEmpty()
                ? copy.remove(random.nextInt(copy.size())) : null;
        WeatherType fear = random.nextBoolean() && !copy.isEmpty()
                ? copy.remove(random.nextInt(copy.size())) : null;
        return new WeatherAffinity(affinity, fear);
    }

    /** 下界 / 末地：没有天气因素。 */
    public static WeatherAffinity none() {
        return new WeatherAffinity(null, null);
    }
}
