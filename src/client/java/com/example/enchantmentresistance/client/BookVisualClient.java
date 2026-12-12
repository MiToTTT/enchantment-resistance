package com.example.enchantmentresistance.client;

import net.minecraft.core.BlockPos;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 客机记住每座附魔台上实体书的显示状态（由服务端推来）。
 */
public final class BookVisualClient {

    /** 一本书的三个状态：显示、摊开、合上。 */
    public record State(boolean visible, boolean open, boolean closed) {
    }

    private static final Map<BlockPos, State> STATES = new ConcurrentHashMap<>();

    private BookVisualClient() {
    }

    public static void put(BlockPos pos, State state) {
        if (pos == null) {
            return;
        }
        if (state == null || !state.visible()) {
            STATES.remove(pos);
        } else {
            STATES.put(pos, state);
        }
    }

    public static State get(BlockPos pos) {
        return pos == null ? null : STATES.get(pos);
    }

    public static void clear() {
        STATES.clear();
    }
}
