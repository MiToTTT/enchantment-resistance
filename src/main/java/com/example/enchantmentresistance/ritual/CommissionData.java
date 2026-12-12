package com.example.enchantmentresistance.ritual;

/**
 * 一条已经掷好的委托（渲染用的文字 + 交付用的编码）。
 */
public record CommissionData(String result, String need, String cost, String product,
                             String weather, int tier, int count) {
}
