package com.example.enchantmentresistance.ritual;

import com.example.enchantmentresistance.EnchantmentResistance;
import com.mojang.serialization.Codec;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * 图书馆注册表的存盘：每座图书馆的坐标 + 登记时的知识状态。
 *
 * <p>只用来做「一个村庄只能一座」的判定和重载恢复；知识等级本身仍以讲台方块实体为准。
 */
public final class LibrarySavedData extends SavedData {

    /** 一行一座：「x,z,level,accumulated,lastTick」，用 ; 连接。 */
    public static final Codec<LibrarySavedData> CODEC =
            Codec.STRING.xmap(LibrarySavedData::decode, LibrarySavedData::encode);

    public static final SavedDataType<LibrarySavedData> TYPE = new SavedDataType<>(
            EnchantmentResistance.id("libraries"), LibrarySavedData::new, CODEC, DataFixTypes.LEVEL);

    private final LibraryRegistry registry = new LibraryRegistry();

    public LibraryRegistry registry() {
        return this.registry;
    }

    private static LibrarySavedData decode(String encoded) {
        LibrarySavedData data = new LibrarySavedData();
        if (encoded == null || encoded.isEmpty()) {
            return data;
        }
        for (String part : encoded.split(";")) {
            String[] bits = part.split(",");
            if (bits.length < 5) {
                continue;
            }
            try {
                int x = Integer.parseInt(bits[0]);
                int z = Integer.parseInt(bits[1]);
                int level = Integer.parseInt(bits[2]);
                long accumulated = Long.parseLong(bits[3]);
                long lastTick = Long.parseLong(bits[4]);
                data.registry.register(x, z, VillageKnowledge.of(level, accumulated, lastTick));
            } catch (NumberFormatException ignored) {
                // 坏行直接跳过
            }
        }
        return data;
    }

    private String encode() {
        StringBuilder builder = new StringBuilder();
        for (LibraryRegistry.Library library : this.registry.libraries()) {
            if (builder.length() > 0) {
                builder.append(';');
            }
            builder.append(library.x()).append(',')
                    .append(library.z()).append(',')
                    .append(library.knowledge().level()).append(',')
                    .append(library.knowledge().accumulatedTicks()).append(',')
                    .append(library.knowledge().lastTick());
        }
        return builder.toString();
    }
}
