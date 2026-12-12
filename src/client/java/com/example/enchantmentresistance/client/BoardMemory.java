package com.example.enchantmentresistance.client;

import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

/**
 * 客户端记住「每座讲台上次打开的是哪一页」。
 *
 * <p>目前只存在内存里：退出游戏就忘。等方块实体的数据同步接上，这份就该换成
 * 服务端下发。
 */
public final class BoardMemory {

    /** 讲台的两页。 */
    public enum Page {
        READ,
        BOARD
    }

    private static final Map<BlockPos, Page> PAGES = new HashMap<>();

    /** 最近一次打开的讲台坐标（菜单数据没同步上时的兜底）。 */
    private static BlockPos lastPos;

    /** 从委托板返回讲台时置位，避免 init 里又被自动弹回委托板。 */
    private static boolean suppressAutoOpen;

    private BoardMemory() {
    }

    public static Page pageOf(BlockPos pos) {
        if (pos == null) {
            return Page.READ;
        }
        return PAGES.getOrDefault(pos, Page.READ);
    }

    public static void remember(BlockPos pos, Page page) {
        if (pos == null) {
            return;
        }
        PAGES.put(pos, page);
    }

    public static void setLastPos(BlockPos pos) {
        lastPos = pos;
    }

    public static BlockPos lastPos() {
        return lastPos;
    }

    public static boolean consumeSuppress() {
        boolean value = suppressAutoOpen;
        suppressAutoOpen = false;
        return value;
    }

    public static void suppressOnce() {
        suppressAutoOpen = true;
    }

    public static void clear() {
        PAGES.clear();
        lastPos = null;
        suppressAutoOpen = false;
    }
}
