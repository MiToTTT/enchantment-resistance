package com.example.enchantmentresistance.ritual;

import java.util.List;

/**
 * 一场具体的仪式委托：哪一档、出什么、要多少权重、刚需是什么、材料几种。
 *
 * <p>刚需（{@link Required}）不计入材料的名单。
 */
public record RitualDefinition(
        RitualType type,
        RitualType.ProductOption product,
        int requiredWeight,
        List<Required> essentials,
        int materialKinds,
        List<RitualMaterials.Entry> specificPool,
        WeatherAffinity weather
) {

    /** 刚需：必须自己拿出的一件东西。 */
    public record Required(String itemId, int count) {
    }

    public RitualDefinition {
        essentials = List.copyOf(essentials);
        specificPool = List.copyOf(specificPool);
        if (materialKinds < 2 || materialKinds > 3) {
            throw new IllegalArgumentException("材料种类只能是 2 或 3：" + materialKinds);
        }
    }

    public int tier() {
        return type.tier();
    }
}
