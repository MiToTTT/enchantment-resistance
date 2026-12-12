package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客机 → 服务端：记录讲台上次看的是哪一页。
 */
public record SetLecternPagePayload(BlockPos pos, boolean boardPage) implements CustomPacketPayload {

    public static final Type<SetLecternPagePayload> TYPE = new Type<>(EnchantmentResistance.id("set_lectern_page"));

    public static final StreamCodec<FriendlyByteBuf, SetLecternPagePayload> CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBlockPos(payload.pos());
                buf.writeBoolean(payload.boardPage());
            },
            buf -> new SetLecternPagePayload(buf.readBlockPos(), buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
