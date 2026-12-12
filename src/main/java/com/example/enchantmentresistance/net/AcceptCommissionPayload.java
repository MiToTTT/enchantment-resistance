package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客机 → 服务端：接下第 row 条委托（交材料、开始计时）。
 */
public record AcceptCommissionPayload(BlockPos pos, int row) implements CustomPacketPayload {

    public static final Type<AcceptCommissionPayload> TYPE =
            new Type<>(EnchantmentResistance.id("accept_commission"));

    public static final StreamCodec<ByteBuf, AcceptCommissionPayload> CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, AcceptCommissionPayload::pos,
                    ByteBufCodecs.VAR_INT, AcceptCommissionPayload::row,
                    AcceptCommissionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
