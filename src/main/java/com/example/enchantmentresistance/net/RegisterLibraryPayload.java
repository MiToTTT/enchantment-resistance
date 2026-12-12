package com.example.enchantmentresistance.net;

import com.example.enchantmentresistance.EnchantmentResistance;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 客机 → 服务端：在这座讲台建立图书馆。
 *
 * <p>委托板是一个独立界面，打开时会把讲台菜单关掉，所以不能靠菜单按钮；
 * 这里直接带上坐标。
 */
public record RegisterLibraryPayload(BlockPos pos) implements CustomPacketPayload {

    public static final Type<RegisterLibraryPayload> TYPE =
            new Type<>(EnchantmentResistance.id("register_library"));

    public static final StreamCodec<ByteBuf, RegisterLibraryPayload> CODEC =
            StreamCodec.composite(BlockPos.STREAM_CODEC, RegisterLibraryPayload::pos,
                    RegisterLibraryPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
