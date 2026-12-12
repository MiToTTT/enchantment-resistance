package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客机 → 服务端：重做第 index 条仪式记录。
 */
public record RedoRecordPayload(BlockPos pos, int index) implements CustomPacketPayload {

    public static final Type<RedoRecordPayload> TYPE = new Type<>(EnchantmentResistance.id("redo_record"));

    public static final StreamCodec<FriendlyByteBuf, RedoRecordPayload> CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, RedoRecordPayload::pos,
                    ByteBufCodecs.VAR_INT, RedoRecordPayload::index,
                    RedoRecordPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
