package com.example.enchantmentresistance.ritual;

import java.util.Random;

/**
 * 掷几条完整委托，肉眼检查档位、刚需与材料是否合理。
 *
 * <pre>
 *   java com.example.enchantmentresistance.ritual.RitualSample
 * </pre>
 */
public final class RitualSample {

    public static void main(String[] args) {
        Random random = new Random(2026);
        for (RitualType type : RitualType.values()) {
            show(type, random);
        }
    }

    private static void show(RitualType type, Random random) {
        System.out.println("== " + type.name() + "  tier " + type.tier()
                + "  weight " + type.weight() + "  share " + type.sharePercent() + "%");
        for (int i = 0; i < 2; i++) {
            RitualDefinition def = RitualFactory.roll(random, type);
            RitualOrders.Order order = RitualOrders.roll(random, def);
            if (order == null) {
                System.out.println("  (roll failed)");
                continue;
            }
            StringBuilder line = new StringBuilder("  ");
            line.append(order.ritual().product().label()).append(" | ");
            for (RitualDefinition.Required required : order.essentials()) {
                line.append("[").append(required.itemId())
                        .append(" x").append(required.count()).append("] ");
            }
            line.append("| ");
            for (OfferingBuilder.Picked picked : order.offering().materials()) {
                line.append(picked.entry().itemId()).append(" x").append(picked.count()).append("  ");
            }
            line.append("-> ").append(order.offering().total())
                    .append(" / ").append(def.requiredWeight())
                    .append("  kinds ").append(order.offering().materials().size());
            System.out.println(line);
        }
    }

    private RitualSample() {
    }
}
