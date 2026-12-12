package com.example.enchantmentresistance.ritual;

import java.util.List;
import java.util.Random;

/**
 * 把一场仪式落成玩家看到的委托：刚需 + 材料清单。
 *
 * <p>刚需是恒定项，材料才走 {@link OfferingBuilder} 的那套规则。
 */
public final class RitualOrders {

    private RitualOrders() {
    }

    /** 一条完整的委托。 */
    public record Order(
            RitualDefinition ritual,
            List<RitualDefinition.Required> essentials,
            OfferingBuilder.Offering offering
    ) {
        public boolean isValid() {
            return offering != null;
        }
    }

    /**
     * 掷出一条委托。
     *
     * @return 材料凑不出来时返回 null（调用方应当换一场仪式或重掷）
     */
    public static Order roll(Random random, RitualDefinition ritual) {
        OfferingBuilder.Offering offering = OfferingBuilder.build(
                random,
                ritual.requiredWeight(),
                RitualMaterials.GENERIC,
                ritual.specificPool(),
                ritual.materialKinds()
        );
        if (offering == null) {
            return null;
        }
        return new Order(ritual, ritual.essentials(), offering);
    }
}
