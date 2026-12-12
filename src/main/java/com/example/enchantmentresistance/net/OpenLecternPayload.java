package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客机 → 服务端：从委托板回到这座讲台的原版书页。
 *
 * <p>委托板打开时会把讲台菜单关掉，所以"返回"只能由服务端重新打开讲台菜单。
 */
public record OpenLecternPayload(BlockPos pos) implements CustomPacketPayload {

    public static final Type<OpenLecternPayload> TYPE =
            new Type<>(EnchantmentResistance.id("open_lectern_read"));

    public static final StreamCodec<ByteBuf, OpenLecternPayload> CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, OpenLecternPayload::pos,
                    OpenLecternPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
