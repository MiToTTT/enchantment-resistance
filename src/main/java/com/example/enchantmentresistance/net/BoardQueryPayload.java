package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客机 → 服务端：请求一座讲台的委托板状态。
 */
public record BoardQueryPayload(BlockPos pos) implements CustomPacketPayload {

    public static final Type<BoardQueryPayload> TYPE = new Type<>(EnchantmentResistance.id("board_query"));

    public static final StreamCodec<FriendlyByteBuf, BoardQueryPayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeBlockPos(payload.pos()),
            buf -> new BoardQueryPayload(buf.readBlockPos()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
