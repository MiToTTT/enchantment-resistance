package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客机 → 服务端：拒绝第 row 条委托。
 */
public record RejectCommissionPayload(BlockPos pos, int row) implements CustomPacketPayload {

    public static final Type<RejectCommissionPayload> TYPE =
            new Type<>(EnchantmentResistance.id("reject_commission"));

    public static final StreamCodec<FriendlyByteBuf, RejectCommissionPayload> CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, RejectCommissionPayload::pos,
                    ByteBufCodecs.VAR_INT, RejectCommissionPayload::row,
                    RejectCommissionPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
