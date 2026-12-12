package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 服务端 → 客机：委托板的一整屏状态。
 *
 * <p>每行编成「档位|产物|所需|亲和|畏惧」；空串表示这一行没有委托。
 * 记录是 5 条「档位|文字」，用 ; 连接。
 */
public record BoardStatePayload(BlockPos pos, boolean registered, int level, int shelves,
                                long accumulated, long pendingFinish, int pendingCount,
                                String pendingResult, String row0, String row1, String row2, String row3,
                                String records)
        implements CustomPacketPayload {

    public static final Type<BoardStatePayload> TYPE = new Type<>(EnchantmentResistance.id("board_state"));

    public static final StreamCodec<FriendlyByteBuf, BoardStatePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBlockPos(p.pos());
                buf.writeBoolean(p.registered());
                buf.writeVarInt(p.level());
                buf.writeVarInt(p.shelves());
                buf.writeLong(p.accumulated());
                buf.writeLong(p.pendingFinish());
                buf.writeVarInt(p.pendingCount());
                buf.writeUtf(p.pendingResult());
                buf.writeUtf(p.row0());
                buf.writeUtf(p.row1());
                buf.writeUtf(p.row2());
                buf.writeUtf(p.row3());
                buf.writeUtf(p.records());
            },
            buf -> new BoardStatePayload(buf.readBlockPos(), buf.readBoolean(), buf.readVarInt(),
                    buf.readVarInt(), buf.readLong(), buf.readLong(), buf.readVarInt(),
                    buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf()));

    /** 从讲台实体拼出一整屏状态。 */
    public static BoardStatePayload of(BlockPos pos,
                                       com.example.enchantmentresistance.ritual.LecternLibrary library,
                                       com.example.enchantmentresistance.ritual.LecternBoard board) {
        String pending = board.enchantmentResistance$pendingResult();
        String records = String.join(";", recordWithStatus(board, 0), recordWithStatus(board, 1),
                recordWithStatus(board, 2), recordWithStatus(board, 3), recordWithStatus(board, 4));
        return new BoardStatePayload(pos, library.enchantmentResistance$registered(), library.enchantmentResistance$level(),
                library.enchantmentResistance$shelves(), library.enchantmentResistance$accumulated(),
                board.enchantmentResistance$pendingFinish(), board.enchantmentResistance$pendingCount(),
                pending == null ? "" : pending,
                row(board, 0), row(board, 1), row(board, 2), row(board, 3), records);
    }

    private static String recordWithStatus(com.example.enchantmentresistance.ritual.LecternBoard board, int index) {
        String line = board.enchantmentResistance$record(index);
        if (line == null || line.isEmpty()) {
            return "";
        }
        return line + "|" + board.enchantmentResistance$recordStatus(index);
    }

    private static String row(com.example.enchantmentresistance.ritual.LecternBoard board, int index) {
        String result = board.enchantmentResistance$rowResult(index);
        if (result == null || result.isEmpty()) {
            return "";
        }
        String weather = board.enchantmentResistance$rowWeather(index);
        return board.enchantmentResistance$rowTier(index) + "|" + result + "|" + board.enchantmentResistance$rowNeed(index)
                + "|" + (weather == null ? "" : weather);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
