package com.example.enchantmentresistance.enchant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;

import java.util.HashMap;
import java.util.Map;

/**
 * 区块的主群系（该区块内权重最大的群系）。
 *
 * <p>技术上没有直接「区块主群系」的接口，这里在区块内按 4×4 的网格取样，
 * 取出现次数最多的那个；采样点都在同一高度（台子所在的 y）。
 */
public final class DominantBiome {

    private DominantBiome() {
    }

    /** 区块的主群系。 */
    public static Holder<Biome> of(ServerLevel level, ChunkPos chunk, int y) {
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Holder<Biome>> holders = new HashMap<>();
        for (int dx = 2; dx < 16; dx += 4) {
            for (int dz = 2; dz < 16; dz += 4) {
                BlockPos sample = new BlockPos(chunk.getMinBlockX() + dx, y,
                        chunk.getMinBlockZ() + dz);
                Holder<Biome> biome = level.getBiome(sample);
                String id = idOf(biome);
                counts.merge(id, 1, Integer::sum);
                holders.putIfAbsent(id, biome);
            }
        }
        String best = "";
        int bestCount = -1;
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (entry.getValue() > bestCount) {
                best = entry.getKey();
                bestCount = entry.getValue();
            }
        }
        return holders.getOrDefault(best, level.getBiome(new BlockPos(
                chunk.getMinBlockX() + 8, y, chunk.getMinBlockZ() + 8)));
    }

    public static String idOf(ServerLevel level, ChunkPos chunk, int y) {
        return idOf(of(level, chunk, y));
    }

    public static String idOf(Holder<Biome> biome) {
        return biome.unwrapKey().map(key -> key.identifier().toString()).orElse("");
    }
}
