package com.example.enchantmentresistance.ritual;

/**
 * 能当作天气条件的几种天气。
 *
 * <p>候选由村庄所在群系决定：无降水的群系只会有晴天和雷暴，寒冷的群系用降雪代替降雨。
 */
public enum WeatherType {

    CLEAR("gui.enchantment_resistance.weather.clear"),
    RAIN("gui.enchantment_resistance.weather.rain"),
    SNOW("gui.enchantment_resistance.weather.snow"),
    THUNDER("gui.enchantment_resistance.weather.thunder");

    private final String translationKey;

    WeatherType(String translationKey) {
        this.translationKey = translationKey;
    }

    public String translationKey() {
        return translationKey;
    }

    public net.minecraft.network.chat.Component label() {
        return net.minecraft.network.chat.Component.translatable(translationKey);
    }

    /** 有降水吗（晴天没有）。 */
    public boolean isPrecipitation() {
        return this != CLEAR;
    }
}
