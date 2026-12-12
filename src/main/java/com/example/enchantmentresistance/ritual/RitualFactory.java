package com.example.enchantmentresistance.ritual;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 按档位造一场具体的仪式委托。
 *
 * <ul>
 *   <li>产物从该档的产物列表里**平分随机**</li>
 *   <li>书类：需求权重 = 档位权重；刚需 1 本书</li>
 *   <li>附魔金苹果：先掷 1–5 颗，需求权重 = 颗数 × 40，刚需金苹果 = 颗数</li>
 *   <li>材料种类：III 级固定 3 种；I / II 级在 2–3 种里随机</li>
 *   <li>专属池按等级取：I 级抽 I 池，II 级抽 II 池，III 级抽 III 池</li>
 * </ul>
 */
public final class RitualFactory {

    /** 附魔金苹果一颗的权重。 */
    public static final int GOLDEN_APPLE_WEIGHT = 40;

    /** 附魔金苹果一次产出的颗数范围。 */
    public static final int GOLDEN_APPLE_MIN = 1;
    public static final int GOLDEN_APPLE_MAX = 5;

    private RitualFactory() {
    }

    /** 材料种类数：III 级固定 3 种；I / II 级在 2–3 种里随机。 */
    public static int rollMaterialKinds(Random random, int tier) {
        return tier >= 3 ? 3 : 2 + random.nextInt(2);
    }

    /** 掷出一场仪式，天气关系用 {@link WeatherAffinity#none()}。 */
    public static RitualDefinition roll(Random random, RitualType type) {
        return roll(random, type, WeatherAffinity.none());
    }

    /** 掷出一场仪式。 */
    public static RitualDefinition roll(Random random, RitualType type, WeatherAffinity weather) {
        RitualType.ProductOption[] options = type.products();
        RitualType.ProductOption product = options[random.nextInt(options.length)];

        List<RitualDefinition.Required> essentials = new ArrayList<>();
        int requiredWeight;

        if (product.kind() == ProductKind.GOLDEN_APPLE) {
            int count = GOLDEN_APPLE_MIN + random.nextInt(GOLDEN_APPLE_MAX - GOLDEN_APPLE_MIN + 1);
            essentials.add(new RitualDefinition.Required(ProductKind.GOLDEN_APPLE.essentialItem(), count));
            requiredWeight = count * GOLDEN_APPLE_WEIGHT;
        } else {
            essentials.add(new RitualDefinition.Required(product.kind().essentialItem(), 1));
            requiredWeight = type.weight();
        }
        // 给村民的辛苦费：档位总权重去掉一个 0（÷10），不计入材料权重
        essentials.add(new RitualDefinition.Required("minecraft:emerald", Math.max(1, type.weight() / 10)));

        return new RitualDefinition(
                type,
                product,
                requiredWeight,
                essentials,
                rollMaterialKinds(random, type.tier()),
                RitualMaterials.poolForTier(type.tier()),
                weather
        );
    }
}
