package com.example.enchantmentresistance.ritual;

/**
 * 能当作天气条件的几种天气。
 *
 * <p>候选由村庄所在群系决定：无降水的群系只会有晴天和雷暴，寒冷的群系用降雪代替降雨。
 */
public enum WeatherType {

    CLEAR("晴天"),
    RAIN("降雨"),
    SNOW("降雪"),
    THUNDER("雷暴");

    private final String label;

    WeatherType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** 有降水吗（晴天没有）。 */
    public boolean isPrecipitation() {
        return this != CLEAR;
    }
}
