package com.example.enchantmentresistance.ritual;

import net.minecraft.server.level.ServerLevel;

/**
 * 每个维度一份图书馆注册表，落在世界的存盘数据里。
 */
public final class LibraryRegistries {

    private LibraryRegistries() {
    }

    public static LibraryRegistry of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(LibrarySavedData.TYPE).registry();
    }

    /** 注册表变动后标脏，等世界保存时落盘。 */
    public static void markDirty(ServerLevel level) {
        LibrarySavedData data = level.getDataStorage().get(LibrarySavedData.TYPE);
        if (data != null) {
            data.setDirty();
        }
    }
}
