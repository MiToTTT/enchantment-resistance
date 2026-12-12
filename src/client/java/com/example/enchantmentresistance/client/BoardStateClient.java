package com.example.enchantmentresistance.client;

import com.example.enchantmentresistance.net.BoardStatePayload;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

/**
 * 客机缓存的委托板状态，按讲台坐标存。
 */
public final class BoardStateClient {

    private static final Map<BlockPos, BoardStatePayload> STATES = new HashMap<>();

    private BoardStateClient() {
    }

    public static void put(BoardStatePayload payload) {
        STATES.put(payload.pos(), payload);
    }

    public static BoardStatePayload get(BlockPos pos) {
        return pos == null ? null : STATES.get(pos);
    }

    public static void clear() {
        STATES.clear();
    }
}
