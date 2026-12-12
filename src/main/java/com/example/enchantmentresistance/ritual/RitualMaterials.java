package com.example.enchantmentresistance.ritual;

import java.util.List;
import java.util.ArrayList;

/**
 * 仪式材料的权重表。
 *
 * <p>由 tools/gen_ritual_materials.py 从设计稿生成，手改会被覆盖。
 * <p>玩家不能改这些数值：它们随 jar 编译进去。
 */
public final class RitualMaterials {

    /** 一种材料：物品 id、等级（通用池为 "-"）、权重、堆叠上限。 */
    public record Entry(String itemId, String pool, String grade, int weight, int stackSize) {
    }

    /** 通用材料池：同一件材料在任何仪式里的权重都是这个固定值。 */
    public static final List<Entry> GENERIC = List.of(
            new Entry("copper_ingot", "通用", "-", 1, 64),
            new Entry("iron_ingot", "通用", "-", 1, 64),
            new Entry("gold_ingot", "通用", "-", 2, 64),
            new Entry("lapis_lazuli", "通用", "-", 1, 64),
            new Entry("#minecraft:wool", "通用", "-", 1, 64),
            new Entry("leather", "通用", "-", 1, 64),
            new Entry("feather", "通用", "-", 2, 64),
            new Entry("gunpowder", "通用", "-", 1, 64),
            new Entry("slime_ball", "通用", "-", 2, 64),
            new Entry("egg", "通用", "-", 1, 16),
            new Entry("ink_sac", "通用", "-", 2, 64),
            new Entry("pufferfish", "通用", "-", 3, 64),
            new Entry("glowstone_dust", "通用", "-", 1, 64),
            new Entry("cactus", "通用", "-", 1, 64),
            new Entry("rabbit_hide", "通用", "-", 4, 64),
            new Entry("quartz", "通用", "-", 1, 64),
            new Entry("nether_wart", "通用", "-", 3, 64)
    );

    /** 专属权重池：每场仪式各自的材料清单，权重按该仪式难度单独定。 */
    public static final List<Entry> SPECIFIC = List.of(
            new Entry("nether_star", "III", "III", 180, 64),
            new Entry("totem_of_undying", "III", "III", 60, 1),
            new Entry("cactus_flower", "I", "I", 5, 64),
            new Entry("cactus_flower", "II", "I", 5, 64),
            new Entry("rabbit_foot", "II", "II", 9, 64),
            new Entry("rabbit_foot", "III", "II", 9, 64),
            new Entry("wither_skeleton_skull", "II", "III", 46, 64),
            new Entry("wither_skeleton_skull", "III", "III", 46, 64),
            new Entry("glow_berries", "I", "I", 2, 64),
            new Entry("glow_berries", "II", "I", 2, 64),
            new Entry("glow_berries", "III", "I", 2, 64),
            new Entry("crying_obsidian", "II", "II", 7, 64),
            new Entry("crying_obsidian", "III", "II", 7, 64),
            new Entry("echo_shard", "III", "III", 37, 64),
            new Entry("magma_cream", "II", "II", 5, 64),
            new Entry("phantom_membrane", "II", "II", 14, 64),
            new Entry("sculk", "I", "II", 6, 64),
            new Entry("sculk", "II", "II", 6, 64),
            new Entry("sculk", "III", "II", 6, 64),
            new Entry("ghast_tear", "II", "II", 9, 64),
            new Entry("ghast_tear", "III", "II", 9, 64),
            new Entry("ender_pearl", "II", "II", 11, 16),
            new Entry("azalea", "I", "I", 5, 64),
            new Entry("azalea", "II", "I", 5, 64),
            new Entry("azalea", "III", "I", 5, 64),
            new Entry("heavy_core", "III", "III", 120, 1),
            new Entry("sea_pickle", "I", "I", 1, 64),
            new Entry("heart_of_the_sea", "III", "III", 45, 64),
            new Entry("sponge", "III", "III", 26, 64),
            new Entry("turtle_egg", "I", "I", 9, 64),
            new Entry("turtle_egg", "II", "I", 9, 64),
            new Entry("turtle_egg", "III", "I", 9, 64),
            new Entry("conduit", "III", "III", 90, 64),
            new Entry("blaze_rod", "II", "II", 6, 64),
            new Entry("armadillo_scute", "I", "II", 4, 64),
            new Entry("armadillo_scute", "II", "II", 4, 64),
            new Entry("flowering_azalea", "I", "I", 5, 64),
            new Entry("flowering_azalea", "II", "I", 5, 64),
            new Entry("flowering_azalea", "III", "I", 5, 64),
            new Entry("amethyst_shard", "II", "II", 4, 64),
            new Entry("amethyst_shard", "III", "II", 4, 64),
            new Entry("chorus_flower", "II", "II", 13, 64),
            new Entry("chorus_flower", "III", "II", 13, 64),
            new Entry("apple", "I", "I", 2, 64),
            new Entry("apple", "II", "I", 2, 64),
            new Entry("shroomlight", "II", "II", 4, 64),
            new Entry("shroomlight", "III", "II", 4, 64),
            new Entry("blue_ice", "II", "II", 5, 64),
            new Entry("blue_ice", "III", "II", 5, 64),
            new Entry("honey_bottle", "I", "I", 2, 16),
            new Entry("honeycomb", "I", "I", 2, 64),
            new Entry("ancient_debris", "II", "III", 18, 64),
            new Entry("ancient_debris", "III", "III", 18, 64),
            new Entry("diamond", "II", "II", 6, 64),
            new Entry("diamond", "III", "II", 6, 64),
            new Entry("nautilus_shell", "I", "II", 19, 64),
            new Entry("nautilus_shell", "II", "II", 19, 64),
            new Entry("nautilus_shell", "III", "II", 19, 64),
            new Entry("dragon_breath", "III", "III", 24, 64)
    );

    /** 某档仪式可用的专属材料（按「所在池」筛）。 */
    public static List<Entry> poolForTier(int tier) {
        String key = tier >= 3 ? "III" : tier == 2 ? "II" : "I";
        List<Entry> result = new ArrayList<>();
        for (Entry entry : SPECIFIC) {
            if (key.equals(entry.pool())) {
                result.add(entry);
            }
        }
        return result;
    }

    private RitualMaterials() {
    }
}
