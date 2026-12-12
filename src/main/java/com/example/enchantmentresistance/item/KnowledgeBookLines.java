package com.example.enchantmentresistance.item;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 每本智识之书收的附魔线。
 *
 * <p>九本基础书（含地质学基础、沼泽）+ 四本变体；变体在基础书上追加专属附魔，
 * 异界书是下界 + 末地。
 */
public final class KnowledgeBookLines {

    private static final Map<String, List<String>> LINES = new LinkedHashMap<>();

    static {
        LINES.put("ocean", List.of(
                "minecraft:respiration",
                "minecraft:loyalty",
                "minecraft:riptide",
                "minecraft:depth_strider"
        ));
        LINES.put("forest", List.of(
                "minecraft:efficiency",
                "minecraft:lunge",
                "minecraft:bane_of_arthropods"
        ));
        LINES.put("winter", List.of(
                "minecraft:unbreaking",
                "minecraft:feather_falling",
                "minecraft:projectile_protection",
                "minecraft:power"
        ));
        LINES.put("desert", List.of(
                "minecraft:protection",
                "minecraft:thorns",
                "minecraft:blast_protection",
                "minecraft:sharpness"
        ));
        LINES.put("badlands", List.of(
                "minecraft:silk_touch",
                "minecraft:sweeping_edge",
                "minecraft:channeling",
                "minecraft:quick_charge"
        ));
        LINES.put("nether", List.of(
                "minecraft:fire_protection",
                "minecraft:fire_aspect",
                "minecraft:smite",
                "minecraft:flame"
        ));
        LINES.put("end", List.of(
                "minecraft:fortune",
                "minecraft:infinity",
                "minecraft:looting",
                "minecraft:multishot",
                "minecraft:piercing"
        ));
        LINES.put("cave", List.of(
                "minecraft:aqua_affinity",
                "minecraft:density",
                "minecraft:breach",
                "minecraft:wind_burst"
        ));
        LINES.put("swamp", List.of(
                "minecraft:luck_of_the_sea",
                "minecraft:lure",
                "minecraft:impaling"
        ));
        LINES.put("otherworld", concat("nether", "end"));
        // 变体书：基础线 + 该变体的专属附魔
        LINES.put("deepsea", append("ocean", "enchantment_resistance:deep_sea_strider"));
        LINES.put("jungle", append("forest", "enchantment_resistance:viet_cong"));
        LINES.put("extremecold", append("winter", "enchantment_resistance:snow-walker"));
    }

    private KnowledgeBookLines() {
    }

    /** 这本书的附魔线；未知的书返回空表。 */
    public static List<String> of(String key) {
        return LINES.getOrDefault(key, List.of());
    }

    /** 基础线 + 额外的专属附魔。 */
    private static List<String> append(String key, String... extra) {
        List<String> result = new java.util.ArrayList<>(LINES.getOrDefault(key, List.of()));
        for (String id : extra) {
            if (!result.contains(id)) {
                result.add(id);
            }
        }
        return List.copyOf(result);
    }

    @SafeVarargs
    private static List<String> concat(String... keys) {
        List<String> result = new java.util.ArrayList<>();
        for (String key : keys) {
            result.addAll(LINES.getOrDefault(key, List.of()));
        }
        return List.copyOf(result);
    }
}
