package com.example.enchantmentresistance.enchant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 群系 → 智识之书。
 *
 * <p>只读模组自己的 {@code enchantment_resistance:book/<key>} 群系标签；
 * 这些标签的值再去引 Fabric 通用标签（{@code #c:is_*}），所以实际来源
 * 只有一层：{@code c:}。判顺序即优先级：洞穴（地下独立群系）→ 沼泽 →
 * 海洋 → 森林 → 寒冬 → 沙漠 → 恶地。下界 / 末地按维度判定。
 *
 * <p>没有对应书的群系返回 null（制书箭头打叉）。
 */
public final class BiomeBooks {

    /** 书种判定顺序 = 优先级，越靠前越优先。 */
    private static final Map<String, TagKey<Biome>> BOOK_TAGS = new LinkedHashMap<>();

    static {
        for (String key : new String[]{"cave", "swamp", "ocean", "forest", "winter", "desert", "badlands"}) {
            BOOK_TAGS.put(key, TagKey.create(Registries.BIOME,
                    Identifier.fromNamespaceAndPath("enchantment_resistance", "book/" + key)));
        }
    }

    private BiomeBooks() {
    }

    public static String keyFor(ServerLevel level, BlockPos pos) {
        if (level.dimension().equals(Level.NETHER)) {
            return "nether";
        }
        if (level.dimension().equals(Level.END)) {
            return "end";
        }
        ChunkPos chunk = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
        Holder<Biome> biome = DominantBiome.of(level, chunk, pos.getY());
        for (Map.Entry<String, TagKey<Biome>> entry : BOOK_TAGS.entrySet()) {
            if (biome.is(entry.getValue())) {
                return entry.getKey();
            }
        }
        return null;
    }
}
