package com.example.enchantmentresistance.wild;

import com.example.enchantmentresistance.EnchantmentResistance;
import com.example.enchantmentresistance.item.KnowledgeBooks;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

import java.util.HashMap;
import java.util.Map;

/**
 * 野外获取：结构箱子里的智识之书。
 *
 * <ul>
 *   <li>与主世界群系绑定的结构只出该群系的书写（沉船/海底废墟/埋藏宝藏→海洋；
 *       丛林神庙/林地府邸→森林；沙漠神殿→沙漠）</li>
 *   <li>通用结构（刷怪笼/废弃矿井/远古城市）出随机书，异界只能从这里的
 *       下界/末地书变体出来</li>
 *   <li>下界/末地的结构出自己群系的书，但不出异界</li>
 * </ul>
 */
public final class WildLoot {

    /** 一张箱子表：基础书、出现概率（p001 5% / p002 1.5625%）、是不是通用结构。 */
    private record Table(String bookKey, float chance, boolean common) {
    }

    private static final Map<String, Table> TABLES = new HashMap<>();

    static {
        for (String path : new String[]{
                "chests/shipwreck_treasure", "chests/underwater_ruin_big",
                "chests/underwater_ruin_small", "chests/buried_treasure"}) {
            TABLES.put(path, new Table("ocean", 0.05F, false));
        }
        for (String path : new String[]{"chests/jungle_temple", "chests/woodland_mansion"}) {
            TABLES.put(path, new Table("forest", 0.05F, false));
        }
        TABLES.put("chests/desert_pyramid", new Table("desert", 0.05F, false));
        for (String path : new String[]{"chests/simple_dungeon", "chests/abandoned_mineshaft",
                "chests/ancient_city"}) {
            TABLES.put(path, new Table("ocean", 0.015625F, true));
        }
        for (String path : new String[]{"chests/nether_bridge", "chests/bastion_treasure",
                "chests/bastion_other", "chests/bastion_bridge", "chests/bastion_hoglin_stable"}) {
            TABLES.put(path, new Table("nether", 0.05F, false));
        }
        TABLES.put("chests/end_city_treasure", new Table("end", 0.05F, false));
        // 群系村庄：企划「群系村庄」= 村庄箱子按村庄群系给书。
        // 平原、热带草原在本版刻意没有对应书（企划 331 行）。
        TABLES.put("chests/village/village_taiga", new Table("winter", 0.05F, false));
        TABLES.put("chests/village/village_snowy", new Table("winter", 0.05F, false));
        TABLES.put("chests/village/village_desert", new Table("desert", 0.05F, false));
    }

    private WildLoot() {
    }

    public static void register() {
        LootTableEvents.MODIFY.register((key, table, source, registries) -> {
            String path = key.identifier().getPath();
            Table config = TABLES.get(path);
            if (config == null) {
                return;
            }
            Item book = KnowledgeBooks.get(config.bookKey());
            if (book == null) {
                return;
            }
            LootPool.Builder pool = LootPool.lootPool()
                    .when(LootItemRandomChanceCondition.randomChance(config.chance()))
                    .add(LootItem.lootTableItem(book))
                    .apply(() -> new WildKnowledgeFunction(config.common()));
            table.withPool(pool);
        });
        EnchantmentResistance.LOGGER.info("enchantment_resistance: wild knowledge books wired into {} loot tables", TABLES.size());
    }
}
