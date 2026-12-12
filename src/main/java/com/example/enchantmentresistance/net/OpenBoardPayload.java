package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客机 → 服务端：打开委托板（讲台的 9 格物品栏）。
 */
public record OpenBoardPayload(BlockPos pos) implements CustomPacketPayload {

    public static final Type<OpenBoardPayload> TYPE = new Type<>(EnchantmentResistance.id("open_board"));

    public static final StreamCodec<FriendlyByteBuf, OpenBoardPayload> CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeBlockPos(payload.pos()),
            buf -> new OpenBoardPayload(buf.readBlockPos()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
